package com.bayoumi.services.azkar;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

public class AbsoluteAzkarIO {

    private static final String UTF8_BOM = "\uFEFF";

    public enum DuplicatePolicy {
        SKIP,
        REPLACE,
        IMPORT_AS_NEW
    }

    public static final class ParseResult {
        private final List<String> entries;
        private final int invalidRowsCount;

        public ParseResult(List<String> entries, int invalidRowsCount) {
            this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
            this.invalidRowsCount = invalidRowsCount;
        }

        public List<String> getEntries() {
            return entries;
        }

        public int getInvalidRowsCount() {
            return invalidRowsCount;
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
        int exportedCount = 0;
        try (BufferedWriter writer = Files.newBufferedWriter(targetFile.toPath(), StandardCharsets.UTF_8)) {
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
        return exportedCount;
    }

    public static List<String> parseImportFile(File sourceFile) throws IOException {
        return parseImportFileDetailed(sourceFile).getEntries();
    }

    public static ParseResult parseImportFileDetailed(File sourceFile) throws IOException {
        Objects.requireNonNull(sourceFile, "sourceFile must not be null");
        String rawContent = new String(Files.readAllBytes(sourceFile.toPath()), StandardCharsets.UTF_8);
        if (rawContent.startsWith(UTF8_BOM)) {
            rawContent = rawContent.substring(1);
        }
        if (isCsvFile(sourceFile)) {
            return parseCsvFirstColumn(rawContent);
        }
        return new ParseResult(filterNonEmptyEntries(parsePlainTextLines(rawContent)), 0);
    }

    public static ImportSummary importIntoDatabase(Connection connection, List<String> candidates) throws SQLException {
        return importIntoDatabase(connection, candidates, DuplicatePolicy.SKIP);
    }

    public static ImportSummary importIntoDatabase(Connection connection, List<String> candidates,
                                                   DuplicatePolicy duplicatePolicy) throws SQLException {
        Objects.requireNonNull(connection, "connection must not be null");
        Objects.requireNonNull(candidates, "candidates must not be null");
        Objects.requireNonNull(duplicatePolicy, "duplicatePolicy must not be null");

        synchronized (connection) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                if (duplicatePolicy == DuplicatePolicy.REPLACE) {
                    try (PreparedStatement clearStmt = connection.prepareStatement("DELETE FROM absolute_zekr;")) {
                        clearStmt.executeUpdate();
                    }
                }
                Set<String> seenTexts = duplicatePolicy == DuplicatePolicy.IMPORT_AS_NEW
                        ? new HashSet<>()
                        : loadExistingTexts(connection);

                int addedCount = 0;
                int skippedCount = 0;
                try (PreparedStatement insertStatement = connection.prepareStatement("INSERT INTO absolute_zekr (TEXT) VALUES(?)")) {
                    for (String candidate : candidates) {
                        String trimmed = candidate == null ? "" : candidate.trim();
                        if (trimmed.isEmpty()) {
                            continue;
                        }
                        if (duplicatePolicy == DuplicatePolicy.IMPORT_AS_NEW || seenTexts.add(trimmed)) {
                            insertStatement.setString(1, trimmed);
                            insertStatement.addBatch();
                            addedCount++;
                        } else {
                            skippedCount++;
                        }
                    }
                    if (addedCount > 0) {
                        insertStatement.executeBatch();
                    }
                }
                connection.commit();
                return new ImportSummary(addedCount, skippedCount);
            } catch (Exception ex) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                if (ex instanceof SQLException) {
                    throw (SQLException) ex;
                }
                throw new SQLException("Failed to import Azkar batch", ex);
            } finally {
                try {
                    connection.setAutoCommit(previousAutoCommit);
                } catch (SQLException ignored) {
                    // Best-effort autoCommit restoration if connection became unusable.
                }
            }
        }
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

    private static Set<String> loadExistingTexts(Connection connection) throws SQLException {
        Set<String> existingTexts = new HashSet<>();
        try (PreparedStatement statement = connection.prepareStatement("SELECT text FROM absolute_zekr");
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                String existing = resultSet.getString(1);
                if (existing != null) {
                    existingTexts.add(existing.trim());
                }
            }
        }
        return existingTexts;
    }

    private static boolean isCsvFile(File file) {
        return file.getName().toLowerCase(Locale.ROOT).endsWith(".csv");
    }

    private static List<String> parsePlainTextLines(String content) {
        String[] lines = content.split("\\R");
        List<String> entries = new ArrayList<>(lines.length);
        for (String line : lines) {
            entries.add(line);
        }
        return entries;
    }

    private static ParseResult parseCsvFirstColumn(String content) {
        CsvParseOutcome parsedRows = parseCsvRows(content);
        List<String> firstColumn = new ArrayList<>(parsedRows.rows.size());
        int invalidRows = parsedRows.invalidRowsCount;
        for (int rowIndex = 0; rowIndex < parsedRows.rows.size(); rowIndex++) {
            List<String> row = parsedRows.rows.get(rowIndex);
            if (isBlankRow(row)) {
                continue;
            }
            String value = row.get(0).trim();
            if (rowIndex == 0 && "text".equalsIgnoreCase(value)) {
                continue;
            }
            if (value.isEmpty()) {
                invalidRows++;
                continue;
            }
            firstColumn.add(value);
        }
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

    private static final class CsvParseOutcome {
        private final List<List<String>> rows;
        private final int invalidRowsCount;

        private CsvParseOutcome(List<List<String>> rows, int invalidRowsCount) {
            this.rows = rows;
            this.invalidRowsCount = invalidRowsCount;
        }
    }

    private static CsvParseOutcome parseCsvRows(String content) {
        List<List<String>> rows = new ArrayList<>();
        List<String> currentRow = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean currentRowInvalid = false;
        int invalidRowsCount = 0;

        for (int i = 0; i < content.length(); i++) {
            char ch = content.charAt(i);
            if (currentRowInvalid) {
                if (ch == '\r' || ch == '\n') {
                    i = skipCrLfPair(content, i, ch);
                    currentRow.clear();
                    field.setLength(0);
                    currentRowInvalid = false;
                }
                continue;
            }
            if (ch == '"' && field.length() == 0) {
                int closingIndex = findClosingQuote(content, i, field);
                if (closingIndex < 0) {
                    invalidRowsCount++;
                    currentRowInvalid = true;
                    currentRow.clear();
                    field.setLength(0);
                    break;
                }
                i = closingIndex;
            } else if (ch == ',') {
                currentRow.add(field.toString());
                field.setLength(0);
            } else if (ch == '\r' || ch == '\n') {
                i = skipCrLfPair(content, i, ch);
                finishRow(rows, currentRow, field);
                currentRow = new ArrayList<>();
            } else {
                field.append(ch);
            }
        }
        if (!currentRowInvalid && (field.length() > 0 || !currentRow.isEmpty())) {
            finishRow(rows, currentRow, field);
        }
        return new CsvParseOutcome(rows, invalidRowsCount);
    }

    private static int findClosingQuote(String content, int openingQuoteIndex, StringBuilder field) {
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
        return -1;
    }

    private static int skipCrLfPair(String content, int index, char ch) {
        if (ch == '\r' && index + 1 < content.length() && content.charAt(index + 1) == '\n') {
            return index + 1;
        }
        return index;
    }

    private static void finishRow(List<List<String>> rows, List<String> currentRow, StringBuilder field) {
        currentRow.add(field.toString());
        rows.add(currentRow);
        field.setLength(0);
    }

    private static String escapeCsvField(String value) {
        boolean needsQuotes = value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r");
        if (!needsQuotes) {
            return value;
        }
        return '"' + value.replace("\"", "\"\"") + '"';
    }
}
