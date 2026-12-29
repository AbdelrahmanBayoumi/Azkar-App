package com.bayoumi.services.azkar;

import com.bayoumi.services.azkar.AbsoluteAzkarIO.DuplicatePolicy;
import com.bayoumi.services.azkar.AbsoluteAzkarIO.ImportSummary;
import com.bayoumi.services.azkar.AbsoluteAzkarIO.ParseResult;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class AbsoluteAzkarIOTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void exportsAndImportsPlainTextPreservingArabicAndSkippingBlanks() throws Exception {
        File txtFile = tempFolder.newFile("azkar.txt");
        List<String> azkar = Arrays.asList("سبحان الله", "", "  الحمد لله  ", "سبحان الله");

        int exported = AbsoluteAzkarIO.exportAzkar(azkar, txtFile);
        List<String> imported = AbsoluteAzkarIO.parseImportFile(txtFile);

        assertEquals(3, exported);
        assertEquals(Arrays.asList("سبحان الله", "الحمد لله", "سبحان الله"), imported);
    }

    @Test
    public void exportsAndImportsCsvWithBomQuotesCommasAndNewlines() throws Exception {
        File csvFile = tempFolder.newFile("azkar.csv");
        List<String> azkar = Arrays.asList(
                "لا إله إلا الله، وحده لا شريك له",
                "اللهم صل على محمد, \"وعلى آل محمد\"",
                "سبحان الله\nالحمد لله"
        );

        AbsoluteAzkarIO.exportAzkar(azkar, csvFile);
        String raw = new String(Files.readAllBytes(csvFile.toPath()), StandardCharsets.UTF_8);
        assertTrue(raw.startsWith("\uFEFFtext"));

        List<String> imported = AbsoluteAzkarIO.parseImportFile(csvFile);
        assertEquals(azkar, imported);
    }

    @Test
    public void exportsFormulaLikeTextSafelyAndRoundTrips() throws Exception {
        File csvFile = tempFolder.newFile("formulas.csv");
        List<String> azkar = Arrays.asList("=1+1", "'=1+1", "+sum", "-diff", "@mention", "'hello");

        AbsoluteAzkarIO.exportAzkar(azkar, csvFile);
        String raw = new String(Files.readAllBytes(csvFile.toPath()), StandardCharsets.UTF_8);
        assertTrue(raw.contains("'=1+1"));
        assertTrue(raw.contains("''=1+1"));

        List<String> imported = AbsoluteAzkarIO.parseImportFile(csvFile);
        assertEquals(azkar, imported);
    }

    @Test
    public void unclosedQuoteDoesNotConsumeSubsequentQuotedRecord() throws Exception {
        File csvFile = tempFolder.newFile("broken_then_quoted.csv");
        String content = "text\n\"broken\n\"valid\"\nnext\n";
        Files.write(csvFile.toPath(), content.getBytes(StandardCharsets.UTF_8));

        ParseResult parsed = AbsoluteAzkarIO.parseImportFileDetailed(csvFile);
        assertEquals(Arrays.asList("valid", "next"), parsed.getEntries());
        assertEquals(1, parsed.getInvalidRowsCount());
        assertEquals(2, parsed.getInvalidRows().get(0).getRowNumber());
    }

    @Test
    public void malformedFinalLineWithoutTrailingNewlinePreservesValidRows() throws Exception {
        File csvFile1 = tempFolder.newFile("final_bad_quote.csv");
        Files.write(csvFile1.toPath(), "text\nvalid\nbad\"quote".getBytes(StandardCharsets.UTF_8));
        ParseResult parsed1 = AbsoluteAzkarIO.parseImportFileDetailed(csvFile1);
        assertEquals(Collections.singletonList("valid"), parsed1.getEntries());
        assertEquals(1, parsed1.getInvalidRowsCount());
        assertEquals(3, parsed1.getInvalidRows().get(0).getRowNumber());

        File csvFile2 = tempFolder.newFile("final_trailing_after_quote.csv");
        Files.write(csvFile2.toPath(), "text\nvalid\n\"abc\"def".getBytes(StandardCharsets.UTF_8));
        ParseResult parsed2 = AbsoluteAzkarIO.parseImportFileDetailed(csvFile2);
        assertEquals(Collections.singletonList("valid"), parsed2.getEntries());
        assertEquals(1, parsed2.getInvalidRowsCount());
        assertEquals(3, parsed2.getInvalidRows().get(0).getRowNumber());
    }

    @Test
    public void malformedMultilineRecordDoesNotImportContinuationLines() throws Exception {
        File csvFile = tempFolder.newFile("multiline_malformed.csv");
        String content = "text\n\"first\nsecond\nthird\"oops\nvalid\n";
        Files.write(csvFile.toPath(), content.getBytes(StandardCharsets.UTF_8));

        ParseResult parsed = AbsoluteAzkarIO.parseImportFileDetailed(csvFile);
        assertEquals(Collections.singletonList("valid"), parsed.getEntries());
        assertEquals(1, parsed.getInvalidRowsCount());
    }

    @Test
    public void returnsEmptyListForBlankImportFile() throws Exception {
        File emptyTxt = tempFolder.newFile("empty.txt");
        Files.write(emptyTxt.toPath(), "\n  \r\n\t\n".getBytes(StandardCharsets.UTF_8));

        assertEquals(Collections.emptyList(), AbsoluteAzkarIO.parseImportFile(emptyTxt));
    }

    @Test(expected = CharacterCodingException.class)
    public void rejectsMalformedUtf8Bytes() throws Exception {
        File invalidUtf8 = tempFolder.newFile("bad_encoding.txt");
        Files.write(invalidUtf8.toPath(), new byte[]{(byte) 0xFF, (byte) 0xFE, (byte) 0xC3});

        AbsoluteAzkarIO.parseImportFileDetailed(invalidUtf8);
    }

    @Test
    public void recoversFromMalformedQuotesAndReportsRowDetails() throws Exception {
        File badCsv = tempFolder.newFile("malformed.csv");
        String malformedContent = "text\n"
                + "\"سبحان الله\"\n"
                + ",missingFirstCol\n"
                + "\"abc\"def\n"
                + "الحمد لله\n"
                + "\"unclosed quote line\n"
                + "الله أكبر\n";
        Files.write(badCsv.toPath(), malformedContent.getBytes(StandardCharsets.UTF_8));

        ParseResult parsed = AbsoluteAzkarIO.parseImportFileDetailed(badCsv);
        assertEquals(Arrays.asList("سبحان الله", "الحمد لله", "الله أكبر"), parsed.getEntries());
        assertEquals(3, parsed.getInvalidRowsCount());
        assertEquals(3, parsed.getInvalidRows().get(0).getRowNumber());
        assertEquals(4, parsed.getInvalidRows().get(1).getRowNumber());
        assertEquals(6, parsed.getInvalidRows().get(2).getRowNumber());
    }

    @Test
    public void unclosedQuoteDoesNotDiscardInterveningUnquotedAndQuotedColumnRows() throws Exception {
        File csv = tempFolder.newFile("unclosed_before_quoted_col.csv");
        String content = "text\n\"broken\nvalid\nsecond,\"category\"\nnext\n";
        Files.write(csv.toPath(), content.getBytes(StandardCharsets.UTF_8));

        ParseResult parsed = AbsoluteAzkarIO.parseImportFileDetailed(csv);
        assertEquals(Arrays.asList("valid", "second", "next"), parsed.getEntries());
        assertEquals(1, parsed.getInvalidRowsCount());
        assertEquals(2, parsed.getInvalidRows().get(0).getRowNumber());
    }

    @Test
    public void malformedSecondColumnDoesNotImportPreviousMultilineFragments() throws Exception {
        File csv = tempFolder.newFile("bad_second_col_after_multiline.csv");
        String content = "text\n\"first\nfragment\nlast\",bad\"quote\nvalid\n";
        Files.write(csv.toPath(), content.getBytes(StandardCharsets.UTF_8));

        ParseResult parsed = AbsoluteAzkarIO.parseImportFileDetailed(csv);
        assertEquals(Collections.singletonList("valid"), parsed.getEntries());
        assertEquals(1, parsed.getInvalidRowsCount());
        assertEquals(2, parsed.getInvalidRows().get(0).getRowNumber());
    }

    @Test
    public void unclosedSecondaryColumnQuotePreservesSubsequentValidRecords() throws Exception {
        File csv = tempFolder.newFile("unclosed_secondary_col.csv");
        String content = "text,category\nbad,\"broken\nvalid,plain\n\"next\",category\nlast,plain\n";
        Files.write(csv.toPath(), content.getBytes(StandardCharsets.UTF_8));

        ParseResult parsed = AbsoluteAzkarIO.parseImportFileDetailed(csv);
        assertEquals(Arrays.asList("valid", "next", "last"), parsed.getEntries());
        assertEquals(1, parsed.getInvalidRowsCount());
        assertEquals(2, parsed.getInvalidRows().get(0).getRowNumber());
    }

    @Test
    public void unclosedQuoteBeforeCommaPrefixedQuotedFieldPreservesValidRows() throws Exception {
        File csv = tempFolder.newFile("unclosed_before_comma_quoted.csv");
        String content = "text\n\"broken\nvalid\n\",hello\"\nnext\n";
        Files.write(csv.toPath(), content.getBytes(StandardCharsets.UTF_8));

        ParseResult parsed = AbsoluteAzkarIO.parseImportFileDetailed(csv);
        assertEquals(Arrays.asList("valid", ",hello", "next"), parsed.getEntries());
        assertEquals(1, parsed.getInvalidRowsCount());
        assertEquals(2, parsed.getInvalidRows().get(0).getRowNumber());
    }

    @Test
    public void exportCsvQuotesSemicolonDelimitedFormulaText() throws Exception {
        File csv = tempFolder.newFile("semicolon_formula.csv");
        List<String> azkar = Collections.singletonList("ذكر;=1+1");
        AbsoluteAzkarIO.exportAzkar(azkar, csv);

        String exported = new String(Files.readAllBytes(csv.toPath()), StandardCharsets.UTF_8);
        assertTrue(exported.contains("\"ذكر;=1+1\""));
        assertEquals(azkar, AbsoluteAzkarIO.parseImportFile(csv));
    }

    @Test
    public void importIntoDatabaseSkipsExistingAndReplacesMatchingOnly() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:");
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE absolute_zekr (id INTEGER PRIMARY KEY AUTOINCREMENT, text TEXT);");
            statement.execute("INSERT INTO absolute_zekr (text) VALUES ('سبحان الله');");
            statement.execute("INSERT INTO absolute_zekr (text) VALUES ('لا إله إلا الله');");

            ImportSummary skipped = AbsoluteAzkarIO.importIntoDatabase(
                    connection,
                    Arrays.asList("سبحان الله", "الحمد لله", "الحمد لله"),
                    DuplicatePolicy.SKIP
            );
            assertEquals(1, skipped.getAddedCount());
            assertEquals(2, skipped.getSkippedDuplicatesCount());

            ImportSummary asNew = AbsoluteAzkarIO.importIntoDatabase(
                    connection,
                    Collections.singletonList("سبحان الله"),
                    DuplicatePolicy.IMPORT_AS_NEW
            );
            assertEquals(1, asNew.getAddedCount());
            assertEquals(0, asNew.getSkippedDuplicatesCount());

            // Replace matching only must preserve unrelated existing entry 'لا إله إلا الله'
            ImportSummary replaced = AbsoluteAzkarIO.importIntoDatabase(
                    connection,
                    Arrays.asList("سبحان الله", "الله أكبر", "الله أكبر"),
                    DuplicatePolicy.REPLACE
            );
            assertEquals(2, replaced.getAddedCount());
            assertEquals(1, replaced.getSkippedDuplicatesCount());

            List<String> stored = new ArrayList<>();
            try (ResultSet rs = statement.executeQuery("SELECT text FROM absolute_zekr ORDER BY text")) {
                while (rs.next()) {
                    stored.add(rs.getString(1));
                }
            }
            assertEquals(Arrays.asList("الحمد لله", "الله أكبر", "سبحان الله", "لا إله إلا الله"), stored);
        }
    }
}
