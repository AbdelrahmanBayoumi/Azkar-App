package com.bayoumi.storage.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

public class AbsoluteZekrRepository extends JdbcRepository {

    public static final class ZekrRow {
        private final int id;
        private final String text;

        public ZekrRow(int id, String text) {
            this.id = id;
            this.text = text;
        }

        public int getId() {
            return id;
        }

        public String getText() {
            return text;
        }
    }

    public static final class BatchImportResult {
        private final int addedCount;
        private final int skippedDuplicatesCount;

        public BatchImportResult(int addedCount, int skippedDuplicatesCount) {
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

    public AbsoluteZekrRepository(Supplier<Connection> connectionSupplier) {
        super(connectionSupplier, "Database");
    }

    public List<ZekrRow> findAll() throws SQLException {
        final Connection connection = requireConnection();
        final List<ZekrRow> rows = new ArrayList<>();
        synchronized (connection) {
            try (PreparedStatement statement = connection.prepareStatement("SELECT id, text FROM absolute_zekr");
                 ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    rows.add(new ZekrRow(resultSet.getInt("id"), resultSet.getString("text")));
                }
            }
        }
        return rows;
    }

    public List<String> findAllTexts() throws SQLException {
        final Connection connection = requireConnection();
        final List<String> texts = new ArrayList<>();
        synchronized (connection) {
            try (PreparedStatement statement = connection.prepareStatement("SELECT text FROM absolute_zekr");
                 ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    String value = resultSet.getString("text");
                    if (value != null) {
                        texts.add(value);
                    }
                }
            }
        }
        return texts;
    }

    public void deleteAll() throws SQLException {
        final Connection connection = requireConnection();
        synchronized (connection) {
            try (PreparedStatement statement = connection.prepareStatement("DELETE FROM absolute_zekr;")) {
                statement.executeUpdate();
            }
        }
    }

    public void restoreDefaults() throws SQLException {
        final Connection connection = requireConnection();
        runInTransaction(connection, "Failed to restore default Azkar", conn -> {
            try (PreparedStatement deleteStmt = conn.prepareStatement("DELETE FROM absolute_zekr;");
                 PreparedStatement insertStmt = conn.prepareStatement("INSERT INTO absolute_zekr SELECT * FROM absolute_zekr_default;")) {
                deleteStmt.executeUpdate();
                insertStmt.execute();
            }
            return null;
        });
    }

    public void insert(String text) throws SQLException {
        final Connection connection = requireConnection();
        synchronized (connection) {
            try (PreparedStatement statement = connection.prepareStatement("INSERT INTO absolute_zekr (TEXT) VALUES(?)")) {
                statement.setString(1, text);
                statement.execute();
            }
        }
    }

    public void updateText(int id, String newText) throws SQLException {
        final Connection connection = requireConnection();
        synchronized (connection) {
            try (PreparedStatement statement = connection.prepareStatement("UPDATE absolute_zekr SET text = ? WHERE id = ?")) {
                statement.setString(1, newText);
                statement.setInt(2, id);
                statement.executeUpdate();
            }
        }
    }

    public void deleteById(int id) throws SQLException {
        final Connection connection = requireConnection();
        synchronized (connection) {
            try (PreparedStatement statement = connection.prepareStatement("DELETE FROM absolute_zekr WHERE id = ?")) {
                statement.setInt(1, id);
                statement.executeUpdate();
            }
        }
    }

    @FunctionalInterface
    private interface SqlWork<T> {
        T execute(Connection connection) throws SQLException;
    }

    private <T> T runInTransaction(Connection connection, String errorMessage, SqlWork<T> work) throws SQLException {
        synchronized (connection) {
            if (connection.getAutoCommit()) {
                return executeWithManagedTransaction(connection, errorMessage, work);
            }
            return executeWithSavepoint(connection, errorMessage, work);
        }
    }

    private <T> T executeWithManagedTransaction(Connection connection, String errorMessage,
                                                SqlWork<T> work) throws SQLException {
        connection.setAutoCommit(false);
        boolean committed = false;
        boolean rolledBack = false;
        try {
            T result = work.execute(connection);
            connection.commit();
            committed = true;
            return result;
        } catch (Throwable ex) {
            rolledBack = tryRollback(connection, ex);
            throw rethrowTransactionFailure(ex, errorMessage);
        } finally {
            if (committed || rolledBack) {
                restoreAutoCommitQuietly(connection);
            }
        }
    }

    private <T> T executeWithSavepoint(Connection connection, String errorMessage,
                                       SqlWork<T> work) throws SQLException {
        Savepoint savepoint = connection.setSavepoint();
        try {
            T result = work.execute(connection);
            releaseSavepointQuietly(connection, savepoint);
            return result;
        } catch (Throwable ex) {
            tryRollbackToSavepoint(connection, savepoint, ex);
            throw rethrowTransactionFailure(ex, errorMessage);
        }
    }

    private static boolean tryRollback(Connection connection, Throwable original) {
        try {
            connection.rollback();
            return true;
        } catch (SQLException rollbackEx) {
            original.addSuppressed(rollbackEx);
            return false;
        }
    }

    private static void tryRollbackToSavepoint(Connection connection, Savepoint savepoint, Throwable original) {
        try {
            connection.rollback(savepoint);
        } catch (SQLException rollbackEx) {
            original.addSuppressed(rollbackEx);
        }
    }

    private static void releaseSavepointQuietly(Connection connection, Savepoint savepoint) {
        try {
            connection.releaseSavepoint(savepoint);
        } catch (SQLException ignored) {
            // Driver may not support explicit savepoint release.
        }
    }

    private static void restoreAutoCommitQuietly(Connection connection) {
        try {
            connection.setAutoCommit(true);
        } catch (SQLException ignored) {
            // Best-effort autoCommit restoration if connection became unusable.
        }
    }

    private static SQLException rethrowTransactionFailure(Throwable ex, String errorMessage) {
        if (ex instanceof SQLException) {
            return (SQLException) ex;
        }
        if (ex instanceof RuntimeException) {
            throw (RuntimeException) ex;
        }
        if (ex instanceof Error) {
            throw (Error) ex;
        }
        return new SQLException(errorMessage, ex);
    }

    public BatchImportResult importBatch(List<String> candidates, boolean skipExisting,
                                         boolean replaceMatchingOnly) throws SQLException {
        final Connection connection = requireConnection();
        return runInTransaction(connection, "Failed to import Azkar batch", conn -> {
            if (replaceMatchingOnly) {
                deleteMatchingTexts(conn, collectUniqueTrimmed(candidates));
            }
            Set<String> seenTexts = (skipExisting && !replaceMatchingOnly)
                    ? loadExistingTrimmedTexts(conn)
                    : new HashSet<>();

            int addedCount = 0;
            int skippedCount = 0;
            try (PreparedStatement insertStatement = conn.prepareStatement("INSERT INTO absolute_zekr (TEXT) VALUES(?)")) {
                for (String candidate : candidates) {
                    String trimmed = candidate == null ? "" : candidate.trim();
                    if (trimmed.isEmpty()) {
                        continue;
                    }
                    if ((!skipExisting && !replaceMatchingOnly) || seenTexts.add(trimmed)) {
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
            return new BatchImportResult(addedCount, skippedCount);
        });
    }

    private static Set<String> collectUniqueTrimmed(List<String> candidates) {
        Set<String> unique = new LinkedHashSet<>();
        for (String candidate : candidates) {
            if (candidate != null) {
                String trimmed = candidate.trim();
                if (!trimmed.isEmpty()) {
                    unique.add(trimmed);
                }
            }
        }
        return unique;
    }

    private static void deleteMatchingTexts(Connection connection, Set<String> textsToReplace) throws SQLException {
        if (textsToReplace.isEmpty()) {
            return;
        }
        List<Integer> idsToDelete = new ArrayList<>();
        try (PreparedStatement selectStatement = connection.prepareStatement("SELECT id, text FROM absolute_zekr");
             ResultSet resultSet = selectStatement.executeQuery()) {
            while (resultSet.next()) {
                String existing = resultSet.getString("text");
                if (existing != null && textsToReplace.contains(existing.trim())) {
                    idsToDelete.add(resultSet.getInt("id"));
                }
            }
        }
        if (idsToDelete.isEmpty()) {
            return;
        }
        try (PreparedStatement deleteStatement = connection.prepareStatement("DELETE FROM absolute_zekr WHERE id = ?")) {
            for (int id : idsToDelete) {
                deleteStatement.setInt(1, id);
                deleteStatement.addBatch();
            }
            deleteStatement.executeBatch();
        }
    }

    private static Set<String> loadExistingTrimmedTexts(Connection connection) throws SQLException {
        Set<String> existingTexts = new HashSet<>();
        try (PreparedStatement statement = connection.prepareStatement("SELECT text FROM absolute_zekr");
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                String existing = resultSet.getString("text");
                if (existing != null) {
                    existingTexts.add(existing.trim());
                }
            }
        }
        return existingTexts;
    }
}
