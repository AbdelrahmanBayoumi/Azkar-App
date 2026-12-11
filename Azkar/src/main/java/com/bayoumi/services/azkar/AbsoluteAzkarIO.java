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
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

public class AbsoluteAzkarIO {

    private static final String UTF8_BOM = "\uFEFF";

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

    public static void exportAzkar(List<String> azkarTexts, File targetFile) throws IOException {
        Objects.requireNonNull(azkarTexts, "azkarTexts must not be null");
        Objects.requireNonNull(targetFile, "targetFile must not be null");
        boolean isCsv = isCsvFile(targetFile);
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
                writer.write(isCsv ? escapeCsvField(trimmed) : trimmed);
                writer.newLine();
            }
        }
    }

    public static List<String> parseImportFile(File sourceFile) throws IOException {
        Objects.requireNonNull(sourceFile, "sourceFile must not be null");
        String rawContent = new String(Files.readAllBytes(sourceFile.toPath()), StandardCharsets.UTF_8);
        if (rawContent.startsWith(UTF8_BOM)) {
            rawContent = rawContent.substring(1);
        }
        List<String> rawEntries = isCsvFile(sourceFile)
                ? parseCsvFirstColumn(rawContent)
                : parsePlainTextLines(rawContent);

        Set<String> deduplicated = new LinkedHashSet<>();
        for (String entry : rawEntries) {
            String trimmed = entry.trim();
            if (!trimmed.isEmpty()) {
                deduplicated.add(trimmed);
            }
        }
        return new ArrayList<>(deduplicated);
    }

    public static ImportSummary importIntoDatabase(Connection connection, List<String> candidates) throws SQLException {
        Objects.requireNonNull(connection, "connection must not be null");
        Objects.requireNonNull(candidates, "candidates must not be null");
        synchronized (connection) {
            Set<String> existingTexts = loadExistingTexts(connection);

            int addedCount = 0;
            int skippedCount = 0;
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try (PreparedStatement insertStatement = connection.prepareStatement("INSERT INTO absolute_zekr (TEXT) VALUES(?)")) {
                for (String candidate : candidates) {
                    String trimmed = candidate == null ? "" : candidate.trim();
                    if (trimmed.isEmpty()) {
                        continue;
                    }
                    if (existingTexts.add(trimmed)) {
                        insertStatement.setString(1, trimmed);
                        insertStatement.addBatch();
                        addedCount++;
                    } else {
                        skippedCount++;
                    }
                }
                insertStatement.executeBatch();
                connection.commit();
                return new ImportSummary(addedCount, skippedCount);
            } catch (SQLException ex) {
                connection.rollback();
                throw ex;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        }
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

    private static List<String> parseCsvFirstColumn(String content) {
        List<List<String>> rows = parseCsvRows(content);
        List<String> firstColumn = new ArrayList<>(rows.size());
        for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
            List<String> row = rows.get(rowIndex);
            if (row.isEmpty()) {
                continue;
            }
            String value = row.get(0).trim();
            if (rowIndex == 0 && "text".equalsIgnoreCase(value)) {
                continue;
            }
            firstColumn.add(value);
        }
        return firstColumn;
    }

    private static List<List<String>> parseCsvRows(String content) {
        List<List<String>> rows = new ArrayList<>();
        List<String> currentRow = new ArrayList<>();
        StringBuilder field = new StringBuilder();

        for (int i = 0; i < content.length(); i++) {
            char ch = content.charAt(i);
            if (ch == '"') {
                i = consumeQuotedField(content, i, field);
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
        if (field.length() > 0 || !currentRow.isEmpty()) {
            finishRow(rows, currentRow, field);
        }
        return rows;
    }

    private static int consumeQuotedField(String content, int openingQuoteIndex, StringBuilder field) {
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
        return content.length() - 1;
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
