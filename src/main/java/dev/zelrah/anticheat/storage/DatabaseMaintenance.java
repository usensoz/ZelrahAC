package dev.zelrah.anticheat.storage;

import java.io.File;
import java.sql.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class DatabaseMaintenance {
    private final DatabaseConfig config;
    private final DatabaseRetentionPolicy policy;
    private final String sqlitePath;
    private final Logger logger;
    private final ReentrantLock cleanupLock = new ReentrantLock();
    private final AtomicLong totalDeleted = new AtomicLong();
    private volatile Instant lastCleanup;
    private volatile DatabaseStats cachedStats = new DatabaseStats(0, 0, 0, -1, 0, null, false);

    public DatabaseMaintenance(DatabaseConfig config, DatabaseRetentionPolicy policy, String sqlitePath, Logger logger) {
        this.config = config;
        this.policy = policy;
        this.sqlitePath = sqlitePath;
        this.logger = logger;
    }

    public DatabaseCleanupResult cleanup() {
        if (!cleanupLock.tryLock()) return new DatabaseCleanupResult(0, 0, 0, 0, true);
        long started = System.nanoTime();
        int violations = 0;
        int expired = 0;
        int punishments = 0;
        try (Connection connection = open()) {
            connection.setAutoCommit(false);
            long now = Instant.now().toEpochMilli();
            long violationCutoff = Instant.now().minus(policy.violationDays(), ChronoUnit.DAYS).toEpochMilli();
            long moderationCutoff = Instant.now().minus(policy.moderationDays(), ChronoUnit.DAYS).toEpochMilli();
            expired = markExpired(connection, now);
            violations = deleteBatches(connection, "zelrah_violations", "created_at", violationCutoff);
            punishments = deleteInactivePunishments(connection, moderationCutoff);
            int remainingBudget = Math.max(0, policy.maximumDeletesPerRun() - violations - punishments);
            if (remainingBudget > 0) {
                int trimmedViolations = trimOldest(connection, "zelrah_violations", "1=1",
                        policy.maximumViolationRows(), remainingBudget);
                violations += trimmedViolations;
                remainingBudget -= trimmedViolations;
            }
            if (remainingBudget > 0) punishments += trimOldest(connection, "zelrah_punishments", "active=0",
                    policy.maximumPunishmentRows(), remainingBudget);
            connection.commit();
            compactSqlite(connection);
            totalDeleted.addAndGet((long) violations + punishments);
            lastCleanup = Instant.now();
            logger.info("Database cleanup complete: violations=" + violations + ", expired=" + expired
                    + ", punishments=" + punishments + ", elapsedMs=" + elapsedMillis(started));
            cachedStats = queryStats(false);
            return new DatabaseCleanupResult(violations, expired, punishments, elapsedMillis(started), false);
        } catch (SQLException exception) {
            logger.log(Level.WARNING, "Database cleanup failed", exception);
            return new DatabaseCleanupResult(violations, expired, punishments, elapsedMillis(started), false);
        } finally {
            cleanupLock.unlock();
        }
    }

    public DatabaseStats stats() {
        cachedStats = queryStats(cleanupLock.isLocked());
        return cachedStats;
    }

    public DatabaseStats cachedStats() {
        return cachedStats;
    }

    private DatabaseStats queryStats(boolean running) {
        long violations = 0;
        long punishments = 0;
        long active = 0;
        try (Connection connection = open()) {
            violations = count(connection, "SELECT COUNT(*) FROM zelrah_violations");
            punishments = count(connection, "SELECT COUNT(*) FROM zelrah_punishments");
            active = count(connection, "SELECT COUNT(*) FROM zelrah_punishments WHERE active=1 AND expires_at>" + Instant.now().toEpochMilli());
        } catch (SQLException exception) {
            logger.log(Level.FINE, "Could not read database statistics", exception);
        }
        long bytes = config.type() == DatabaseConfig.Type.SQLITE ? sqliteBytes() : -1L;
        return new DatabaseStats(violations, punishments, active, bytes, totalDeleted.get(), lastCleanup, running);
    }

    private int markExpired(Connection connection, long now) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE zelrah_punishments SET active=0, revoked_at=?, revoked_by='SYSTEM:expired' WHERE active=1 AND expires_at<=?")) {
            statement.setLong(1, now);
            statement.setLong(2, now);
            return statement.executeUpdate();
        }
    }

    private int deleteInactivePunishments(Connection connection, long cutoff) throws SQLException {
        int total = 0;
        while (total < policy.maximumDeletesPerRun()) {
            int deleted = deleteBatch(connection, "zelrah_punishments", "active=0 AND expires_at", cutoff,
                    Math.min(policy.batchSize(), policy.maximumDeletesPerRun() - total));
            total += deleted;
            if (deleted == 0) break;
        }
        return total;
    }

    private int deleteBatches(Connection connection, String table, String timeColumn, long cutoff) throws SQLException {
        int total = 0;
        while (total < policy.maximumDeletesPerRun()) {
            int deleted = deleteBatch(connection, table, timeColumn, cutoff,
                    Math.min(policy.batchSize(), policy.maximumDeletesPerRun() - total));
            total += deleted;
            if (deleted == 0) break;
        }
        return total;
    }

    private int deleteBatch(Connection connection, String table, String condition, long cutoff, int limit) throws SQLException {
        String sql = "DELETE FROM " + table + " WHERE id IN (SELECT id FROM (SELECT id FROM " + table
                + " WHERE " + condition + "<? ORDER BY id LIMIT ?) expired_rows)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, cutoff);
            statement.setInt(2, limit);
            return statement.executeUpdate();
        }
    }

    private int trimOldest(Connection connection, String table, String condition, int maximumRows, int budget) throws SQLException {
        long rows = count(connection, "SELECT COUNT(*) FROM " + table);
        int excess = (int) Math.min(Integer.MAX_VALUE, Math.max(0L, rows - maximumRows));
        int target = Math.min(excess, budget);
        int total = 0;
        while (total < target) {
            int limit = Math.min(policy.batchSize(), target - total);
            String sql = "DELETE FROM " + table + " WHERE id IN (SELECT id FROM (SELECT id FROM " + table
                    + " WHERE " + condition + " ORDER BY id LIMIT ?) oldest_rows)";
            int deleted;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, limit);
                deleted = statement.executeUpdate();
            }
            total += deleted;
            if (deleted == 0) break;
        }
        return total;
    }

    private void compactSqlite(Connection connection) {
        if (config.type() != DatabaseConfig.Type.SQLITE) return;
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA wal_checkpoint(PASSIVE)");
            statement.execute("PRAGMA incremental_vacuum(1000)");
        } catch (SQLException exception) {
            logger.log(Level.FINE, "SQLite incremental compaction was unavailable", exception);
        }
    }

    private Connection open() throws SQLException {
        Connection connection = DriverManager.getConnection(config.jdbcUrl(sqlitePath), config.username(), config.password());
        if (config.type() == DatabaseConfig.Type.SQLITE) try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA busy_timeout=5000");
        }
        return connection;
    }

    private static long count(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
            return result.next() ? result.getLong(1) : 0L;
        }
    }

    private long sqliteBytes() {
        File database = new File(sqlitePath);
        return database.length() + new File(sqlitePath + "-wal").length() + new File(sqlitePath + "-shm").length();
    }

    private static long elapsedMillis(long started) {
        return (System.nanoTime() - started) / 1_000_000L;
    }
}
