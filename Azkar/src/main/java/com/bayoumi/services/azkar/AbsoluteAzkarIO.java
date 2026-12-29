package com.bayoumi.services.azkar;

import com.bayoumi.storage.repository.AbsoluteZekrRepository;
import com.bayoumi.storage.repository.AbsoluteZekrRepository.BatchImportResult;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class AbsoluteAzkarIO {

    private static final String UTF8_BOM = "\uFEFF";

    public enum DuplicatePolicy {
        SKIP,
        REPLACE,
        IMPORT_AS_NEW
    }

    public static final class InvalidRow {
        private final int rowNumber;
        private final String reason;

        public InvalidRow(int rowNumber, String reason) {
            this.rowNumber = rowNumber;
            this.reason = reason;
        }

        public int getRowNumber() {
            return rowNumber;
        }

        public String getReason() {
            return reason;
        }
    }

    public static final class ParseResult {
        private final List<String> entries;
        private final List<InvalidRow> invalidRows;

        public ParseResult(List<String> entries, List<InvalidRow> invalidRows) {
            this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
            this.invalidRows = Collections.unmodifiableList(new ArrayList<>(invalidRows));
        }

        public List<String> getEntries() {
            return entries;
        }

        public List<InvalidRow> getInvalidRows() {
            return invalidRows;
        }

        public int getInvalidRowsCount() {
            return invalidRows.size();
        }
    }

    public static final class ImportSummary {
        private final int addedCount;
        private final int skippedDuplicatesCount;

        public ImportSummary(int addedCount, int skippedDuplicatesCount) {
            this.addedCount = addedCount;
            this.skippedDuplicatesCount = skippedDuplicatesCount;
        }

        public int getAddedCount() {
            return addedCount;
        }

        public int getSkippedDuplicatesCount() {
            return skippedDuplicatesCount;
        }
    }

    private AbsoluteAzkarIO() {
    }

    public static int exportAzkar(List<String> azkarTexts, File targetFile) throws IOException {
        Objects.requireNonNull(azkarTexts, "azkarTexts must not be null");
        Objects.requireNonNull(targetFile, "targetFile must not be null");
        boolean isCsv = isCsvFile(targetFile);
        Path targetPath = targetFile.toPath().toAbsolutePath();
        Path parentDir = targetPath.getParent();
        if (parentDir != null) {
            Files.createDirectories(parentDir);
        }
        Path tempFile = Files.createTempFile(parentDir, ".azkar-export-", ".tmp");
        int exportedCount = 0;
        boolean moved = false;
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(tempFile, StandardCharsets.UTF_8)) {
                if (isCsv) {
                    // Write UTF-8 BOM so Excel opens Arabic CSV exports without encoding corruption.
                    writer.write(UTF8_BOM);
                    writer.write("text");
                    writer.newLine();
                }
                for (String text : azkarTexts) {
                    if (text == null || text.trim().isEmpty()) {
                        continue;
                    }
                    String trimmed = text.trim();
                    String formatted = isCsv ? escapeCsvField(trimmed) : trimmed.replaceAll("\\R+", " ");
                    writer.write(formatted);
                    writer.newLine();
                    exportedCount++;
                }
            }
            moveAtomicallyWithFallback(tempFile, targetPath);
            moved = true;
            return exportedCount;
        } finally {
            if (!moved) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                    // Best-effort cleanup of temporary export file.
                }
            }
        }
    }

    private static void moveAtomicallyWithFallback(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException ex) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public static void writeInvalidRowsReport(List<InvalidRow> invalidRows, File targetFile) throws IOException {
        Objects.requireNonNull(invalidRows, "invalidRows must not be null");
        Objects.requireNonNull(targetFile, "targetFile must not be null");
        Path targetPath = targetFile.toPath().toAbsolutePath();
        Path parentDir = targetPath.getParent();
        if (parentDir != null) {
            Files.createDirectories(parentDir);
        }
        Path tempFile = Files.createTempFile(parentDir, ".azkar-errors-", ".tmp");
        boolean moved = false;
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(tempFile, StandardCharsets.UTF_8)) {
                for (InvalidRow row : invalidRows) {
                    writer.write("Row " + row.getRowNumber() + ": " + row.getReason());
                    writer.newLine();
                }
            }
            moveAtomicallyWithFallback(tempFile, targetPath);
            moved = true;
        } finally {
            if (!moved) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                    // Best-effort cleanup of temporary report file.
                }
            }
        }
    }

    public static List<String> parseImportFile(File sourceFile) throws IOException {
        return parseImportFileDetailed(sourceFile).getEntries();
    }

    public static ParseResult parseImportFileDetailed(File sourceFile) throws IOException {
        Objects.requireNonNull(sourceFile, "sourceFile must not be null");
        String rawContent = decodeStrictUtf8(Files.readAllBytes(sourceFile.toPath()));
        if (rawContent.startsWith(UTF8_BOM)) {
            rawContent = rawContent.substring(1);
        }
        if (isCsvFile(sourceFile)) {
            return parseCsvFirstColumn(rawContent);
        }
        return new ParseResult(filterNonEmptyEntries(parsePlainTextLines(rawContent)), Collections.emptyList());
    }

    private static String decodeStrictUtf8(byte[] bytes) throws CharacterCodingException {
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        return decoder.decode(ByteBuffer.wrap(bytes)).toString();
    }

    public static ImportSummary importIntoDatabase(Connection connection, List<String> candidates) throws SQLException {
        return importIntoDatabase(connection, candidates, DuplicatePolicy.SKIP);
    }

    public static ImportSummary importIntoDatabase(Connection connection, List<String> candidates,
                                                   DuplicatePolicy duplicatePolicy) throws SQLException {
        Objects.requireNonNull(connection, "connection must not be null");
        Objects.requireNonNull(candidates, "candidates must not be null");
        Objects.requireNonNull(duplicatePolicy, "duplicatePolicy must not be null");

        boolean skipExisting = duplicatePolicy == DuplicatePolicy.SKIP;
        boolean replaceMatchingOnly = duplicatePolicy == DuplicatePolicy.REPLACE;
        BatchImportResult result = new AbsoluteZekrRepository(() -> connection)
                .importBatch(candidates, skipExisting, replaceMatchingOnly);
        return new ImportSummary(result.getAddedCount(), result.getSkippedDuplicatesCount());
    }

    private static List<String> filterNonEmptyEntries(List<String> rawEntries) {
        List<String> entries = new ArrayList<>(rawEntries.size());
        for (String entry : rawEntries) {
            if (entry != null) {
                String trimmed = entry.trim();
                if (!trimmed.isEmpty()) {
                    entries.add(trimmed);
                }
            }
        }
        return entries;
    }

    private static boolean isCsvFile(File file) {
        return file.getName().toLowerCase(Locale.ROOT).endsWith(".csv");
    }

    private static List<String> parsePlainTextLines(String content) {
        String[] lines = content.split("\\R");
        List<String> entries = new ArrayList<>(lines.length);
        Collections.addAll(entries, lines);
        return entries;
    }

    private static ParseResult parseCsvFirstColumn(String content) {
        CsvParseOutcome parsedRows = parseCsvRows(content);
        List<String> firstColumn = new ArrayList<>(parsedRows.rows.size());
        List<InvalidRow> invalidRows = new ArrayList<>(parsedRows.invalidRows);
        for (ParsedRow parsedRow : parsedRows.rows) {
            List<String> row = parsedRow.cells;
            if (isBlankRow(row)) {
                continue;
            }
            String value = unescapeFormulaPrefix(row.get(0).trim());
            if (parsedRow.rowNumber == 1 && "text".equalsIgnoreCase(value)) {
                continue;
            }
            if (value.isEmpty()) {
                invalidRows.add(new InvalidRow(parsedRow.rowNumber, "Empty first column"));
                continue;
            }
            firstColumn.add(value);
        }
        invalidRows.sort(Comparator.comparingInt(InvalidRow::getRowNumber));
        return new ParseResult(firstColumn, invalidRows);
    }

    private static boolean isBlankRow(List<String> row) {
        if (row.isEmpty()) {
            return true;
        }
        for (String cell : row) {
            if (cell != null && !cell.trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static final class ParsedRow {
        private final int rowNumber;
        private final List<String> cells;

        private ParsedRow(int rowNumber, List<String> cells) {
            this.rowNumber = rowNumber;
            this.cells = cells;
        }
    }

    private static final class CsvParseOutcome {
        private final List<ParsedRow> rows;
        private final List<InvalidRow> invalidRows;

        private CsvParseOutcome(List<ParsedRow> rows, List<InvalidRow> invalidRows) {
            this.rows = rows;
            this.invalidRows = invalidRows;
        }
    }

    private static CsvParseOutcome parseCsvRows(String content) {
        List<ParsedRow> rows = new ArrayList<>();
        List<InvalidRow> invalidRows = new ArrayList<>();
        List<String> currentRow = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean fieldClosed = false;
        boolean closingQuoteFollowsBoundary = false;
        boolean hasRecoveryCandidate = false;
        int recoveryLineStart = 0;
        int recoveryStartLine = 1;
        int currentRowNumber = 1;
        int physicalLineNumber = 1;
        int currentLineStartIndex = 0;
        int quotedFieldLineStart = 0;
        int quotedFieldStartLine = 1;

        for (int i = 0; i < content.length(); i++) {
            char ch = content.charAt(i);
            if (ch == '"') {
                if (!fieldClosed && field.length() == 0) {
                    quotedFieldLineStart = currentLineStartIndex;
                    quotedFieldStartLine = physicalLineNumber;
                    int closingIndex = findClosingQuote(content, i, field);
                    if (closingIndex < 0) {
                        invalidRows.add(new InvalidRow(currentRowNumber, "Unclosed quote"));
                        if (hasRecoveryCandidate) {
                            i = skipToEndOfLine(content, recoveryLineStart);
                            physicalLineNumber = recoveryStartLine + 1;
                        } else {
                            i = skipToEndOfLine(content, quotedFieldLineStart);
                            physicalLineNumber = quotedFieldStartLine + 1;
                        }
                        currentRowNumber = physicalLineNumber;
                        currentLineStartIndex = i + 1;
                        currentRow.clear();
                        field.setLength(0);
                        fieldClosed = false;
                        closingQuoteFollowsBoundary = false;
                        hasRecoveryCandidate = false;
                        continue;
                    }
                    int crossedNewlines = countNewlines(content, i, closingIndex);
                    physicalLineNumber += crossedNewlines;
                    currentLineStartIndex = lastLineStartBetween(content, i, closingIndex, currentLineStartIndex);
                    char prev = closingIndex > 0 ? content.charAt(closingIndex - 1) : '\n';
                    closingQuoteFollowsBoundary = prev == '\n' || prev == '\r' || prev == ',';
                    if (crossedNewlines > 0 && closingQuoteFollowsBoundary && !hasRecoveryCandidate) {
                        hasRecoveryCandidate = true;
                        recoveryLineStart = quotedFieldLineStart;
                        recoveryStartLine = quotedFieldStartLine;
                    }
                    fieldClosed = true;
                    i = closingIndex;
                } else {
                    invalidRows.add(new InvalidRow(currentRowNumber, "Malformed quote placement"));
                    if (hasRecoveryCandidate) {
                        i = skipToEndOfLine(content, recoveryLineStart);
                        physicalLineNumber = recoveryStartLine + 1;
                    } else {
                        i = skipToEndOfLine(content, i);
                        physicalLineNumber++;
                    }
                    currentRowNumber = physicalLineNumber;
                    currentLineStartIndex = i + 1;
                    currentRow.clear();
                    field.setLength(0);
                    fieldClosed = false;
                    closingQuoteFollowsBoundary = false;
                    hasRecoveryCandidate = false;
                }
            } else if (ch == ',') {
                currentRow.add(field.toString());
                field.setLength(0);
                fieldClosed = false;
                closingQuoteFollowsBoundary = false;
            } else if (ch == '\r' || ch == '\n') {
                i = skipCrLfPair(content, i, ch);
                finishRow(rows, currentRowNumber, currentRow, field);
                currentRow = new ArrayList<>();
                fieldClosed = false;
                closingQuoteFollowsBoundary = false;
                hasRecoveryCandidate = false;
                physicalLineNumber++;
                currentRowNumber = physicalLineNumber;
                currentLineStartIndex = i + 1;
            } else if (fieldClosed) {
                invalidRows.add(new InvalidRow(currentRowNumber, "Unexpected character after closing quote"));
                // Rewind to the physical line where the quoted field began when a later opening quote was matched.
                if (hasRecoveryCandidate) {
                    i = skipToEndOfLine(content, recoveryLineStart);
                    physicalLineNumber = recoveryStartLine + 1;
                } else if (closingQuoteFollowsBoundary) {
                    i = skipToEndOfLine(content, quotedFieldLineStart);
                    physicalLineNumber = quotedFieldStartLine + 1;
                } else {
                    i = skipToEndOfLine(content, i);
                    physicalLineNumber++;
                }
                currentRowNumber = physicalLineNumber;
                currentLineStartIndex = i + 1;
                currentRow.clear();
                field.setLength(0);
                fieldClosed = false;
                closingQuoteFollowsBoundary = false;
                hasRecoveryCandidate = false;
            } else {
                field.append(ch);
            }
        }
        if (field.length() > 0 || !currentRow.isEmpty() || fieldClosed) {
            finishRow(rows, currentRowNumber, currentRow, field);
        }
        return new CsvParseOutcome(rows, invalidRows);
    }

    private static int findClosingQuote(String content, int openingQuoteIndex, StringBuilder field) {
        int startLen = field.length();
        for (int i = openingQuoteIndex + 1; i < content.length(); i++) {
            char ch = content.charAt(i);
            if (ch == '"') {
                if (i + 1 < content.length() && content.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else {
                    return i;
                }
            } else {
                field.append(ch);
            }
        }
        field.setLength(startLen);
        return -1;
    }

    private static int skipToEndOfLine(String content, int fromIndex) {
        for (int i = fromIndex; i < content.length(); i++) {
            char ch = content.charAt(i);
            if (ch == '\r' || ch == '\n') {
                return skipCrLfPair(content, i, ch);
            }
        }
        return content.length();
    }

    private static int countNewlines(String content, int startInclusive, int endInclusive) {
        int count = 0;
        int limit = Math.min(endInclusive, content.length() - 1);
        for (int i = startInclusive; i <= limit; i++) {
            char ch = content.charAt(i);
            if (ch == '\r' || ch == '\n') {
                i = skipCrLfPair(content, i, ch);
                count++;
            }
        }
        return count;
    }

    private static int lastLineStartBetween(String content, int startInclusive, int endInclusive, int fallback) {
        int limit = Math.min(endInclusive, content.length() - 1);
        for (int i = limit; i >= startInclusive; i--) {
            char ch = content.charAt(i);
            if (ch == '\n' || ch == '\r') {
                return skipCrLfPair(content, i, ch) + 1;
            }
        }
        return fallback;
    }

    private static int skipCrLfPair(String content, int index, char ch) {
        if (ch == '\r' && index + 1 < content.length() && content.charAt(index + 1) == '\n') {
            return index + 1;
        }
        return index;
    }

    private static void finishRow(List<ParsedRow> rows, int rowNumber, List<String> currentRow, StringBuilder field) {
        currentRow.add(field.toString());
        rows.add(new ParsedRow(rowNumber, currentRow));
        field.setLength(0);
    }

    private static boolean isFormulaTrigger(char ch) {
        return ch == '=' || ch == '+' || ch == '-' || ch == '@' || ch == '\t' || ch == '\r';
    }

    private static boolean needsFormulaPrefix(String value) {
        int i = 0;
        while (i < value.length() && value.charAt(i) == '\'') {
            i++;
        }
        return i < value.length() && isFormulaTrigger(value.charAt(i));
    }

    private static String unescapeFormulaPrefix(String value) {
        if (value.length() >= 2 && value.charAt(0) == '\'' && needsFormulaPrefix(value)) {
            return value.substring(1);
        }
        return value;
    }

    private static String escapeCsvField(String value) {
        String safeValue = needsFormulaPrefix(value) ? "'" + value : value;
        boolean needsQuotes = safeValue.contains(",") || safeValue.contains(";")
                || safeValue.contains("\"") || safeValue.contains("\n") || safeValue.contains("\r");
        if (!needsQuotes) {
            return safeValue;
        }
        return '"' + safeValue.replace("\"", "\"\"") + '"';
    }
}
