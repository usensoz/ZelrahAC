package dev.zelrah.anticheat.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseMaintenanceTest {
    @TempDir Path directory;

    @Test
    void deletesOnlyExpiredRetainedDataInBatches() throws Exception {
        Class.forName("org.sqlite.JDBC");
        Path database = directory.resolve("retention.db");
        String url = "jdbc:sqlite:" + database;
        long old = Instant.now().minus(40, ChronoUnit.DAYS).toEpochMilli();
        long recent = Instant.now().minus(2, ChronoUnit.DAYS).toEpochMilli();
        long future = Instant.now().plus(2, ChronoUnit.DAYS).toEpochMilli();
        try (Connection connection = DriverManager.getConnection(url); Statement sql = connection.createStatement()) {
            sql.executeUpdate("CREATE TABLE zelrah_violations (id INTEGER PRIMARY KEY AUTOINCREMENT, created_at BIGINT NOT NULL)");
            sql.executeUpdate("CREATE TABLE zelrah_punishments (id INTEGER PRIMARY KEY AUTOINCREMENT, created_at BIGINT NOT NULL, expires_at BIGINT NOT NULL, active INTEGER NOT NULL, revoked_at BIGINT NULL, revoked_by VARCHAR(64) NULL)");
            sql.executeUpdate("INSERT INTO zelrah_violations(created_at) VALUES (" + old + "),(" + recent + ")");
            sql.executeUpdate("INSERT INTO zelrah_punishments(created_at,expires_at,active) VALUES (" + old + ',' + old
                    + ",0),(" + recent + ',' + future + ",1)");
        }
        DatabaseConfig config = new DatabaseConfig(DatabaseConfig.Type.SQLITE, "", 0, "", "", "", false);
        DatabaseMaintenance maintenance = new DatabaseMaintenance(config,
                new DatabaseRetentionPolicy(30, 30, 6, 50, 100, 100, 100), database.toString(), Logger.getAnonymousLogger());
        DatabaseCleanupResult result = maintenance.cleanup();
        DatabaseStats stats = maintenance.stats();
        assertFalse(result.skipped());
        assertEquals(1, result.deletedViolations());
        assertEquals(1, result.deletedPunishments());
        assertEquals(1, stats.violations());
        assertEquals(1, stats.punishments());
        assertEquals(1, stats.activePunishments());
        assertTrue(stats.fileBytes() > 0);
    }

    @Test
    void marksExpiredActivePunishmentsBeforeRetentionDeletion() throws Exception {
        Class.forName("org.sqlite.JDBC");
        Path database = directory.resolve("expired.db");
        long expired = Instant.now().minus(2, ChronoUnit.DAYS).toEpochMilli();
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database); Statement sql = connection.createStatement()) {
            sql.executeUpdate("CREATE TABLE zelrah_violations (id INTEGER PRIMARY KEY AUTOINCREMENT, created_at BIGINT NOT NULL)");
            sql.executeUpdate("CREATE TABLE zelrah_punishments (id INTEGER PRIMARY KEY AUTOINCREMENT, created_at BIGINT NOT NULL, expires_at BIGINT NOT NULL, active INTEGER NOT NULL, revoked_at BIGINT NULL, revoked_by VARCHAR(64) NULL)");
            sql.executeUpdate("INSERT INTO zelrah_punishments(created_at,expires_at,active) VALUES (" + expired + ',' + expired + ",1)");
        }
        DatabaseConfig config = new DatabaseConfig(DatabaseConfig.Type.SQLITE, "", 0, "", "", "", false);
        DatabaseMaintenance maintenance = new DatabaseMaintenance(config,
                new DatabaseRetentionPolicy(30, 180, 6, 50, 100, 100, 100), database.toString(), Logger.getAnonymousLogger());
        DatabaseCleanupResult result = maintenance.cleanup();
        assertEquals(1, result.expiredPunishments());
        assertEquals(0, result.deletedPunishments());
        assertEquals(0, maintenance.stats().activePunishments());
    }

    @Test
    void hardRowCapDeletesOldestButNeverActivePunishments() throws Exception {
        Class.forName("org.sqlite.JDBC");
        Path database = directory.resolve("cap.db");
        long future = Instant.now().plus(1, ChronoUnit.DAYS).toEpochMilli();
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + database); Statement sql = connection.createStatement()) {
            sql.executeUpdate("CREATE TABLE zelrah_violations (id INTEGER PRIMARY KEY AUTOINCREMENT, created_at BIGINT NOT NULL)");
            sql.executeUpdate("CREATE TABLE zelrah_punishments (id INTEGER PRIMARY KEY AUTOINCREMENT, created_at BIGINT NOT NULL, expires_at BIGINT NOT NULL, active INTEGER NOT NULL, revoked_at BIGINT NULL, revoked_by VARCHAR(64) NULL)");
            for (int i = 0; i < 5; i++) sql.executeUpdate("INSERT INTO zelrah_violations(created_at) VALUES (" + future + ")");
            for (int i = 0; i < 4; i++) sql.executeUpdate("INSERT INTO zelrah_punishments(created_at,expires_at,active) VALUES (" + future + ',' + future + ",0)");
            sql.executeUpdate("INSERT INTO zelrah_punishments(created_at,expires_at,active) VALUES (" + future + ',' + future + ",1)");
        }
        DatabaseConfig config = new DatabaseConfig(DatabaseConfig.Type.SQLITE, "", 0, "", "", "", false);
        DatabaseMaintenance maintenance = new DatabaseMaintenance(config,
                new DatabaseRetentionPolicy(30, 180, 6, 2, 100, 3, 2), database.toString(), Logger.getAnonymousLogger());
        maintenance.cleanup();
        DatabaseStats stats = maintenance.stats();
        assertEquals(3, stats.violations());
        assertEquals(2, stats.punishments());
        assertEquals(1, stats.activePunishments());
    }
}
