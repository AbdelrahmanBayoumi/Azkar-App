package com.bayoumi.storage;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

public class FlywayMigrationTest {

    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void migrate_createsLatestSchemaFromScratch() throws Exception {
        String url = databaseUrl();
        Flyway flyway = flyway(url).load();

        flyway.migrate();

        Assert.assertEquals("16", flyway.info().current().getVersion().getVersion());
        try (Connection connection = DriverManager.getConnection(url)) {
            Assert.assertTrue("program_characteristics must exist", tableExists(connection, "program_characteristics"));
            Assert.assertTrue("preferences must exist", tableExists(connection, "preferences"));
            Assert.assertFalse("azkar_settings must be dropped", tableExists(connection, "azkar_settings"));
            Assert.assertFalse("other_settings must be dropped", tableExists(connection, "other_settings"));
            Assert.assertFalse("prayertimes_settings must be dropped", tableExists(connection, "prayertimes_settings"));
            Assert.assertFalse("notification must be dropped", tableExists(connection, "notification"));
            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery("SELECT version FROM program_characteristics")) {
                Assert.assertTrue("program_characteristics must have a version", resultSet.next());
                Assert.assertEquals("1.2.6", resultSet.getString(1));
            }
            Assert.assertEquals("60", preference(connection, "morning_azkar_reminder"));
            Assert.assertEquals("60", preference(connection, "night_azkar_reminder"));
            Assert.assertEquals("ar", preference(connection, "language"));
            assertTypoFixed(connection, "absolute_zekr");
            assertTypoFixed(connection, "absolute_zekr_default");
        }
    }

    private void assertTypoFixed(Connection connection, String tableName) throws SQLException {
        String oldTypo = "أعوذ بالله من الشيطان من نفحه ونفثه وهمزه";
        String fixedText = "أعوذ بالله من الشيطان من نفخه ونفثه وهمزه";
        try (PreparedStatement typoStmt = connection.prepareStatement("SELECT COUNT(*) FROM " + tableName + " WHERE text = ?");
             PreparedStatement fixedStmt = connection.prepareStatement("SELECT COUNT(*) FROM " + tableName + " WHERE text = ?")) {
            typoStmt.setString(1, oldTypo);
            try (ResultSet rs = typoStmt.executeQuery()) {
                Assert.assertTrue(rs.next());
                Assert.assertEquals(0, rs.getInt(1));
            }
            fixedStmt.setString(1, fixedText);
            try (ResultSet rs = fixedStmt.executeQuery()) {
                Assert.assertTrue(rs.next());
                Assert.assertEquals(1, rs.getInt(1));
            }
        }
    }

    @Test
    public void migrate_upgradesExistingSettingsToPreferences() throws Exception {
        String url = databaseUrl();
        flyway(url).target(MigrationVersion.fromVersion("14")).load().migrate();

        try (Connection connection = DriverManager.getConnection(url)) {
            execute(connection,
                    "UPDATE other_settings SET language='en', enable_darkmode=1, enable24=1, "
                            + "hijri_offset=-1, minimized=1, automatic_check_for_updates=0");
            execute(connection,
                    "UPDATE azkar_settings SET audio_name='adhan-custom.mp3', high_period=7, mid_period=12, "
                            + "low_period=22, rear_period=33, stop_azkar=1, selected_period='mid', volume=77");
            execute(connection,
                    "UPDATE prayertimes_settings SET country='Morocco', city='Casablanca', method=3, "
                            + "asr_juristic=1, summer_timing=1, latitude=33.5731, longitude=-7.5898, "
                            + "adhanAudio='morocco.mp3'");
        }

        flyway(url).load().migrate();

        try (Connection connection = DriverManager.getConnection(url)) {
            Map<String, String> expected = new HashMap<>();
            expected.put("language", "en");
            expected.put("enable_dark_mode", "true");
            expected.put("enable_24_format", "true");
            expected.put("hijri_offset", "-1");
            expected.put("minimized", "true");
            expected.put("automatic_check_for_updates", "false");
            expected.put("audio_name", "adhan-custom.mp3");
            expected.put("high_period", "7");
            expected.put("mid_period", "12");
            expected.put("low_period", "22");
            expected.put("rear_period", "33");
            expected.put("is_stopped", "true");
            expected.put("selected_period", "mid");
            expected.put("volume", "77");
            expected.put("country", "Morocco");
            expected.put("city", "Casablanca");
            expected.put("method", "3");
            expected.put("asr_juristic", "1");
            expected.put("summer_timing", "true");
            expected.put("latitude", "33.5731");
            expected.put("longitude", "-7.5898");
            expected.put("adhan_audio", "morocco.mp3");

            for (Map.Entry<String, String> entry : expected.entrySet()) {
                Assert.assertEquals("unexpected preference " + entry.getKey(),
                        entry.getValue(), preference(connection, entry.getKey()));
            }
            Assert.assertFalse("azkar_settings must be dropped", tableExists(connection, "azkar_settings"));
            Assert.assertFalse("other_settings must be dropped", tableExists(connection, "other_settings"));
            Assert.assertFalse("prayertimes_settings must be dropped", tableExists(connection, "prayertimes_settings"));
        }
    }

    @Test
    public void migrate_isIdempotentOnAnAlreadyMigratedDatabase() throws Exception {
        String url = databaseUrl();
        flyway(url).load().migrate();

        int applied = flyway(url).load().migrate().migrationsExecuted;

        Assert.assertEquals("a second migrate must not re-apply migrations", 0, applied);
    }

    private String databaseUrl() throws Exception {
        String path = tempFolder.newFile("data.db").getAbsolutePath();
        Class.forName("org.sqlite.JDBC");
        return "jdbc:sqlite:" + path;
    }

    private static org.flywaydb.core.api.configuration.FluentConfiguration flyway(String url) {
        return Flyway.configure()
                .dataSource(url, "", "")
                .locations("classpath:db/migration")
                .baselineOnMigrate(true);
    }

    private static void execute(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private static boolean tableExists(Connection connection, String table) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT name FROM sqlite_master WHERE type='table' AND name=?")) {
            statement.setString(1, table);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private static String preference(Connection connection, String key) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT value FROM preferences WHERE key=?")) {
            statement.setString(1, key);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getString(1) : null;
            }
        }
    }
}
