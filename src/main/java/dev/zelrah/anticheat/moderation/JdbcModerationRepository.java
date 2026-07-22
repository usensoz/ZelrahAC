package dev.zelrah.anticheat.moderation;

import dev.zelrah.anticheat.storage.DatabaseConfig;

import java.sql.*;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class JdbcModerationRepository implements ModerationRepository {
    private final DatabaseConfig config;
    private final String sqlitePath;
    private final Logger logger;
    private final AtomicInteger pending = new AtomicInteger();
    private final ThreadPoolExecutor writer = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(1024), task -> {
        Thread thread = new Thread(task, "ZelrahAC-ModerationDB");
        thread.setDaemon(true);
        return thread;
    }, new ThreadPoolExecutor.AbortPolicy());
    private volatile Connection connection;

    public JdbcModerationRepository(DatabaseConfig config, String sqlitePath, Logger logger) {
        this.config = config;
        this.sqlitePath = sqlitePath;
        this.logger = logger;
    }

    @Override
    public void start() throws Exception {
        if (config.type() == DatabaseConfig.Type.SQLITE) Class.forName("org.sqlite.JDBC");
        else Class.forName("com.mysql.cj.jdbc.Driver");
        connection = open();
        String primary = config.type() == DatabaseConfig.Type.SQLITE
                ? "INTEGER PRIMARY KEY AUTOINCREMENT" : "BIGINT PRIMARY KEY AUTO_INCREMENT";
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS zelrah_punishments (id " + primary
                    + ", player_uuid VARCHAR(36) NOT NULL, player_name VARCHAR(32) NOT NULL, type VARCHAR(8) NOT NULL, "
                    + "reason VARCHAR(512) NOT NULL, actor VARCHAR(64) NOT NULL, created_at BIGINT NOT NULL, "
                    + "expires_at BIGINT NOT NULL, active INTEGER NOT NULL, revoked_at BIGINT NULL, revoked_by VARCHAR(64) NULL)");
        }
        ensureIndex("idx_zelrah_punishment_player", "player_uuid");
        ensureIndex("idx_zelrah_punishment_active", "active, expires_at");
        ensureIndex("idx_zelrah_punishment_type_actor_player", "type, actor, player_uuid");
        writer.prestartAllCoreThreads();
    }

    private void ensureIndex(String name, String columns) throws SQLException {
        boolean exists = false;
        try (ResultSet indexes = connection.getMetaData().getIndexInfo(null, null, "zelrah_punishments", false, false)) {
            while (indexes.next()) if (name.equalsIgnoreCase(indexes.getString("INDEX_NAME"))) { exists = true; break; }
        }
        if (!exists) try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("CREATE INDEX " + name + " ON zelrah_punishments(" + columns + ")");
        }
    }

    @Override
    public List<ModerationEntry> loadActive(Instant now) {
        return query("SELECT id, player_uuid, player_name, type, reason, actor, created_at, expires_at, active, revoked_at, revoked_by "
                + "FROM zelrah_punishments WHERE active=1 AND expires_at>? ORDER BY created_at DESC", statement ->
                statement.setLong(1, now.toEpochMilli()), 10_000);
    }

    @Override
    public List<ModerationEntry> history(UUID playerId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 100));
        return query("SELECT id, player_uuid, player_name, type, reason, actor, created_at, expires_at, active, revoked_at, revoked_by "
                + "FROM zelrah_punishments WHERE player_uuid=? ORDER BY created_at DESC LIMIT ?", statement -> {
            statement.setString(1, playerId.toString());
            statement.setInt(2, safeLimit);
        }, safeLimit);
    }

    @Override
    public long countDistinctPlayers(PunishmentType type, String actor) {
        if (type == null || actor == null || actor.isBlank()) return 0L;
        String sql = "SELECT COUNT(DISTINCT player_uuid) FROM zelrah_punishments WHERE type=? AND actor=?";
        try (Connection read = open(); PreparedStatement statement = read.prepareStatement(sql)) {
            statement.setString(1, type.name());
            statement.setString(2, truncate(actor.trim(), 64));
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? Math.max(0L, row.getLong(1)) : 0L;
            }
        } catch (SQLException exception) {
            logger.log(Level.WARNING, "Could not count moderation records", exception);
            return 0L;
        }
    }

    private List<ModerationEntry> query(String sql, SqlBinder binder, int maximum) {
        List<ModerationEntry> entries = new ArrayList<>();
        try (Connection read = open(); PreparedStatement statement = read.prepareStatement(sql)) {
            binder.bind(statement);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next() && entries.size() < maximum) entries.add(readEntry(rows));
            }
        } catch (SQLException exception) {
            logger.log(Level.WARNING, "Could not read moderation database", exception);
        }
        return List.copyOf(entries);
    }

    @Override
    public void save(ModerationEntry entry) {
        submit(() -> {
            try (PreparedStatement statement = connection.prepareStatement("INSERT INTO zelrah_punishments "
                    + "(player_uuid, player_name, type, reason, actor, created_at, expires_at, active, revoked_at, revoked_by) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                statement.setString(1, entry.playerId().toString());
                statement.setString(2, entry.playerName());
                statement.setString(3, entry.type().name());
                statement.setString(4, truncate(entry.reason(), 512));
                statement.setString(5, truncate(entry.actor(), 64));
                statement.setLong(6, entry.createdAt().toEpochMilli());
                statement.setLong(7, entry.expiresAt().toEpochMilli());
                statement.setInt(8, entry.active() ? 1 : 0);
                if (entry.revokedAt() == null) statement.setNull(9, Types.BIGINT);
                else statement.setLong(9, entry.revokedAt().toEpochMilli());
                if (entry.revokedBy() == null) statement.setNull(10, Types.VARCHAR);
                else statement.setString(10, truncate(entry.revokedBy(), 64));
                statement.executeUpdate();
            }
        });
    }

    @Override
    public void revoke(UUID playerId, PunishmentType type, Instant revokedAt, String actor) {
        submit(() -> {
            try (PreparedStatement statement = connection.prepareStatement("UPDATE zelrah_punishments SET active=0, revoked_at=?, revoked_by=? WHERE player_uuid=? AND type=? AND active=1")) {
                statement.setLong(1, revokedAt.toEpochMilli());
                statement.setString(2, truncate(actor, 64));
                statement.setString(3, playerId.toString());
                statement.setString(4, type.name());
                statement.executeUpdate();
            }
        });
    }

    @Override
    public void expire(UUID playerId, PunishmentType type, Instant expiredAt) {
        submit(() -> {
            try (PreparedStatement statement = connection.prepareStatement("UPDATE zelrah_punishments "
                    + "SET active=0, revoked_at=?, revoked_by='SYSTEM:expired' "
                    + "WHERE player_uuid=? AND type=? AND active=1 AND expires_at<=?")) {
                statement.setLong(1, expiredAt.toEpochMilli());
                statement.setString(2, playerId.toString());
                statement.setString(3, type.name());
                statement.setLong(4, expiredAt.toEpochMilli());
                statement.executeUpdate();
            }
        });
    }

    private void submit(SqlOperation operation) {
        pending.incrementAndGet();
        try {
            writer.execute(() -> {
                try { operation.run(); }
                catch (SQLException exception) { logger.log(Level.WARNING, "Could not write moderation database", exception); reconnect(); }
                finally { pending.decrementAndGet(); }
            });
        } catch (RejectedExecutionException rejected) {
            pending.decrementAndGet();
            logger.warning("Moderation database queue is full; operation rejected");
        }
    }

    private Connection open() throws SQLException {
        Connection opened = DriverManager.getConnection(config.jdbcUrl(sqlitePath), config.username(), config.password());
        if (config.type() == DatabaseConfig.Type.SQLITE) {
            try (Statement statement = opened.createStatement()) {
                statement.execute("PRAGMA busy_timeout=5000");
            }
        }
        return opened;
    }

    private void reconnect() {
        try {
            Connection old = connection;
            if (old != null) old.close();
            connection = open();
        } catch (SQLException failure) { logger.log(Level.SEVERE, "Moderation database reconnect failed", failure); }
    }

    @Override
    public boolean flush(Duration timeout) {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (pending.get() > 0 && System.nanoTime() < deadline) {
            try { Thread.sleep(5L); }
            catch (InterruptedException exception) { Thread.currentThread().interrupt(); return false; }
        }
        return pending.get() == 0;
    }

    @Override
    public void close() {
        flush(Duration.ofSeconds(5));
        writer.shutdown();
        try { writer.awaitTermination(5, TimeUnit.SECONDS); }
        catch (InterruptedException exception) { Thread.currentThread().interrupt(); }
        try { if (connection != null) connection.close(); }
        catch (SQLException exception) { logger.log(Level.WARNING, "Could not close moderation database", exception); }
    }

    private static ModerationEntry readEntry(ResultSet row) throws SQLException {
        long revoked = row.getLong(10);
        return new ModerationEntry(row.getLong(1), UUID.fromString(row.getString(2)), row.getString(3),
                PunishmentType.valueOf(row.getString(4)), row.getString(5), row.getString(6),
                Instant.ofEpochMilli(row.getLong(7)), Instant.ofEpochMilli(row.getLong(8)), row.getInt(9) == 1,
                row.wasNull() ? null : Instant.ofEpochMilli(revoked), row.getString(11));
    }

    private static String truncate(String value, int limit) {
        return value.length() <= limit ? value : value.substring(0, limit);
    }

    @FunctionalInterface private interface SqlBinder { void bind(PreparedStatement statement) throws SQLException; }
    @FunctionalInterface private interface SqlOperation { void run() throws SQLException; }
}
