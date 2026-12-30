package com.bayoumi.storage;

import com.bayoumi.storage.repository.ProgramCharacteristicsRepository;
import com.bayoumi.util.Constants;
import com.bayoumi.util.Logger;
import org.flywaydb.core.Flyway;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

public class DatabaseManager {

    private static final Set<Connection> COMPROMISED_CONNECTIONS =
            Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private static DatabaseManager databaseManager = null;
    public Connection con = null;

    public static void markConnectionCompromised(Connection connection) {
        if (connection != null) {
            COMPROMISED_CONNECTIONS.add(connection);
        }
    }

    public static void ensureConnectionUsable(Connection connection, String connectionLabel) throws SQLException {
        if (COMPROMISED_CONNECTIONS.contains(connection)) {
            throw new SQLException(connectionLabel + " connection has an uncertain transaction state and must be recreated");
        }
    }

    private DatabaseManager() {
    }

    // skipcq: JAVA-S1049 Singleton intentionally returned directly while callers and tests still access `con`; revisit when `con` is encapsulated.
    public static synchronized DatabaseManager getInstance() {
        if (databaseManager == null) {
            databaseManager = new DatabaseManager();
        }
        return databaseManager;
    }

    public static synchronized void closeIfInitialized() {
        if (databaseManager == null || databaseManager.con == null) {
            return;
        }
        Connection connection = databaseManager.con;
        synchronized (connection) {
            try {
                if (!connection.isClosed()) {
                    connection.close();
                }
            } catch (SQLException ex) {
                Logger.error("Failed to close database connection", ex, DatabaseManager.class.getName() + ".closeIfInitialized()");
            } finally {
                databaseManager.con = null;
            }
        }
    }

    public boolean init() {
        try {
            Flyway.configure()
                    .dataSource("jdbc:sqlite:" + Constants.assetsPath + "/db/data.db", "", "")
                    .baselineOnMigrate(true)
                    .load()
                    .migrate();
            if (!connectToDatabase()) {
                throw new Exception("Cannot init DatabaseManager");
            }
            return true;
        } catch (Exception ex) {
            Logger.error(ex.getLocalizedMessage(), ex, getClass().getName() + ".init()");
        }
        return false;
    }

    private boolean connectToDatabase() {
        try {
            if (con == null) {
                // .... Connect to SQlLite ....
                Class.forName("org.sqlite.JDBC");
                con = DriverManager.getConnection("jdbc:sqlite:" + Constants.assetsPath + "/db/data.db");
                con.prepareStatement("PRAGMA foreign_keys=ON").execute();
                return true;
            }
        } catch (ClassNotFoundException | SQLException ex) {
            con = null;
            Logger.error(ex.getLocalizedMessage(), ex, getClass().getName() + ".connectToDatabase()");
        }
        return false;
    }

    /**
     * Retrieves the ID from the database. If the ID is null or empty, a new one is generated and saved to the database.
     *
     * @return the ID as a string
     */
    public String getID() {
        try {
            return getIDOrThrow();
        } catch (Exception ex) {
            Logger.error(null, ex, getClass().getName() + ".getID()");
        }
        return "";
    }

    public String getIDOrThrow() throws SQLException {
        return new ProgramCharacteristicsRepository(() -> DatabaseManager.getInstance().con).readId();
    }

    public void setID(String ID) {
        try {
            new ProgramCharacteristicsRepository(() -> DatabaseManager.getInstance().con).updateId(ID);
        } catch (SQLException ex) {
            Logger.error(null, ex, getClass().getName() + ".setID(ID: " + ID + ")");
        }
    }
}
