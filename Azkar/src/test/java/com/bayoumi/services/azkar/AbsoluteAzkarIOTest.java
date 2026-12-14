package com.bayoumi.services.azkar;

import com.bayoumi.services.azkar.AbsoluteAzkarIO.DuplicatePolicy;
import com.bayoumi.services.azkar.AbsoluteAzkarIO.ImportSummary;
import com.bayoumi.services.azkar.AbsoluteAzkarIO.ParseResult;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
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
    public void returnsEmptyListForBlankImportFile() throws Exception {
        File emptyTxt = tempFolder.newFile("empty.txt");
        Files.write(emptyTxt.toPath(), "\n  \r\n\t\n".getBytes(StandardCharsets.UTF_8));

        assertEquals(Collections.emptyList(), AbsoluteAzkarIO.parseImportFile(emptyTxt));
    }

    @Test
    public void importIntoDatabaseSkipsExistingAndInBatchDuplicates() throws Exception {
        File dbFile = tempFolder.newFile("azkar.db");
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE absolute_zekr (id INTEGER PRIMARY KEY AUTOINCREMENT, text TEXT);");
            statement.execute("INSERT INTO absolute_zekr (text) VALUES ('سبحان الله');");

            List<String> candidates = Arrays.asList("سبحان الله", "الحمد لله", "الله أكبر", "الحمد لله");
            ImportSummary summary = AbsoluteAzkarIO.importIntoDatabase(connection, candidates);

            assertEquals(2, summary.getAddedCount());
            assertEquals(2, summary.getSkippedDuplicatesCount());

            try (ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM absolute_zekr")) {
                rs.next();
                assertEquals(3, rs.getInt(1));
            }
        }
    }

    @Test
    public void handlesMalformedCsvQuotesAndSupportsReplaceAndImportAsNewPolicies() throws Exception {
        File badCsv = tempFolder.newFile("malformed.csv");
        String malformedContent = "text\n\"سبحان الله\"\n,missingFirstCol\n\"unclosed quote line";
        Files.write(badCsv.toPath(), malformedContent.getBytes(StandardCharsets.UTF_8));

        ParseResult parsed = AbsoluteAzkarIO.parseImportFileDetailed(badCsv);
        assertEquals(Collections.singletonList("سبحان الله"), parsed.getEntries());
        assertEquals(2, parsed.getInvalidRowsCount());

        File dbFile = tempFolder.newFile("policies.db");
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE absolute_zekr (id INTEGER PRIMARY KEY AUTOINCREMENT, text TEXT);");
            statement.execute("INSERT INTO absolute_zekr (text) VALUES ('سبحان الله');");

            ImportSummary asNew = AbsoluteAzkarIO.importIntoDatabase(
                    connection,
                    Arrays.asList("سبحان الله", "الحمد لله"),
                    DuplicatePolicy.IMPORT_AS_NEW
            );
            assertEquals(2, asNew.getAddedCount());
            assertEquals(0, asNew.getSkippedDuplicatesCount());

            ImportSummary replaced = AbsoluteAzkarIO.importIntoDatabase(
                    connection,
                    Arrays.asList("الله أكبر", "الله أكبر"),
                    DuplicatePolicy.REPLACE
            );
            assertEquals(1, replaced.getAddedCount());
            assertEquals(1, replaced.getSkippedDuplicatesCount());

            try (ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM absolute_zekr")) {
                rs.next();
                assertEquals(1, rs.getInt(1));
            }
        }
    }
}
