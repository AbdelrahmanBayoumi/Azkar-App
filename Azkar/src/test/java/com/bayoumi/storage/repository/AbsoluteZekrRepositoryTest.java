package com.bayoumi.storage.repository;

import com.bayoumi.storage.repository.AbsoluteZekrRepository.BatchImportResult;
import com.bayoumi.storage.repository.AbsoluteZekrRepository.ZekrRow;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class AbsoluteZekrRepositoryTest {

    private Connection connection;
    private AbsoluteZekrRepository repository;

    @Before
    public void setUp() throws SQLException {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        try (Statement stmt = connection.createStatement()) {
            stmt.execute("CREATE TABLE absolute_zekr (id INTEGER PRIMARY KEY AUTOINCREMENT, text TEXT);");
            stmt.execute("INSERT INTO absolute_zekr (text) VALUES ('سبحان الله');");
            stmt.execute("INSERT INTO absolute_zekr (text) VALUES ('الحمد لله');");
        }
        repository = new AbsoluteZekrRepository(() -> connection);
    }

    @After
    public void tearDown() throws SQLException {
        if (connection != null && !connection.isClosed()) {
            connection.close();
        }
    }

    @Test
    public void findAllAndFindAllTexts_keepConnectionOpen() throws SQLException {
        List<ZekrRow> rows = repository.findAll();
        assertFalse(connection.isClosed());
        assertEquals(2, rows.size());
        assertEquals("سبحان الله", rows.get(0).getText());
        assertEquals(Arrays.asList("سبحان الله", "الحمد لله"), repository.findAllTexts());
    }

    @Test
    public void importBatch_replaceMatchingPreservesUnrelatedRows() throws SQLException {
        BatchImportResult result = repository.importBatch(
                Arrays.asList("سبحان الله", "الله أكبر"),
                false,
                true
        );
        assertFalse(connection.isClosed());
        assertEquals(2, result.getAddedCount());
        assertEquals(0, result.getSkippedDuplicatesCount());
        assertEquals(Arrays.asList("الحمد لله", "سبحان الله", "الله أكبر"), repository.findAllTexts());
    }

    @Test(expected = SQLException.class)
    public void findAll_throwsSqlExceptionWhenConnectionNull() throws SQLException {
        new AbsoluteZekrRepository(() -> null).findAll();
    }
}
