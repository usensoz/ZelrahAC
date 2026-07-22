package dev.zelrah.anticheat.storage;

import dev.zelrah.anticheat.check.Violation;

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

public final class JdbcViolationRepository implements ViolationRepository {
    private final DatabaseConfig config;
    private final String sqlitePath;
    private final Logger logger;
    private final ThreadPoolExecutor writer = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(4096), runnable -> {
        Thread thread = new Thread(runnable, "ZelrahAC-Database");
        thread.setDaemon(true);
        return thread;
    }, new ThreadPoolExecutor.AbortPolicy());
    private final AtomicInteger pending = new AtomicInteger();
    private final java.util.concurrent.atomic.AtomicLong dropped = new java.util.concurrent.atomic.AtomicLong();
    private volatile Connection connection;

    public JdbcViolationRepository(DatabaseConfig config, String sqlitePath, Logger logger) {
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
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS zelrah_violations (id " + primary
                    + ", player_uuid VARCHAR(36) NOT NULL, player_name VARCHAR(32) NOT NULL, check_key VARCHAR(64) NOT NULL, "
                    + "violation_level DOUBLE NOT NULL, confidence INTEGER NOT NULL, risk DOUBLE NOT NULL, "
                    + "evidence VARCHAR(2048) NOT NULL, created_at BIGINT NOT NULL)");
        }
        ensureIndex();
        writer.prestartAllCoreThreads();
    }

    private void ensureIndex() throws SQLException {
        boolean exists = false;
        try (ResultSet indexes = connection.getMetaData().getIndexInfo(null, null, "zelrah_violations", false, false)) {
            while (indexes.next()) {
                if ("idx_zelrah_player".equalsIgnoreCase(indexes.getString("INDEX_NAME"))) { exists = true; break; }
            }
        }
        if (!exists) try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("CREATE INDEX idx_zelrah_player ON zelrah_violations(player_uuid)");
        }
    }

    @Override
    public void save(Violation violation) {
        pending.incrementAndGet();
        try {
            writer.execute(() -> {
                try {
                    insert(violation);
                } catch (SQLException exception) {
                    logger.log(Level.WARNING, "Could not persist violation", exception);
                    reconnect();
                } finally {
                    pending.decrementAndGet();
                }
            });
        } catch (RejectedExecutionException rejected) {
            pending.decrementAndGet();
            long count = dropped.incrementAndGet();
            if ((count & (count - 1)) == 0) logger.warning("Violation database queue is full; dropped records=" + count);
        }
    }

    private void insert(Violation violation) throws SQLException {
        String sql = "INSERT INTO zelrah_violations (player_uuid, player_name, check_key, violation_level, confidence, risk, evidence, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, violation.playerId().toString());
            statement.setString(2, violation.playerName());
            statement.setString(3, violation.check().key());
            statement.setDouble(4, violation.violationLevel());
            statement.setInt(5, violation.confidence());
            statement.setDouble(6, violation.risk());
            statement.setString(7, truncate(violation.evidence(), 2048));
            statement.setLong(8, violation.time().toEpochMilli());
            statement.executeUpdate();
        }
    }

    private void reconnect() {
        try {
            Connection old = connection;
            if (old != null) old.close();
            connection = open();
        } catch (SQLException reconnectFailure) {
            logger.log(Level.SEVERE, "Database reconnect failed", reconnectFailure);
        }
    }

    @Override
    public List<StoredViolation> find(UUID playerId, int limit) {
        Connection readConnection = null;
        List<StoredViolation> result = new ArrayList<>();
        try {
            readConnection = open();
            try (PreparedStatement statement = readConnection.prepareStatement("SELECT player_name, check_key, violation_level, confidence, risk, evidence, created_at FROM zelrah_violations WHERE player_uuid=? ORDER BY created_at DESC LIMIT ?")) {
                statement.setString(1, playerId.toString());
                statement.setInt(2, Math.max(1, Math.min(limit, 100)));
                try (ResultSet rows = statement.executeQuery()) {
                    while (rows.next()) result.add(new StoredViolation(playerId, rows.getString(1), rows.getString(2),
                            rows.getDouble(3), rows.getInt(4), rows.getDouble(5), rows.getString(6),
                            Instant.ofEpochMilli(rows.getLong(7))));
                }
            }
        } catch (SQLException exception) {
            logger.log(Level.WARNING, "Could not query violations", exception);
        } finally {
            if (readConnection != null) try { readConnection.close(); } catch (SQLException ignored) { }
        }
        return List.copyOf(result);
    }

    @Override
    public boolean flush(Duration timeout) {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (pending.get() > 0 && System.nanoTime() < deadline) {
            Thread.onSpinWait();
            try { Thread.sleep(5L); } catch (InterruptedException exception) { Thread.currentThread().interrupt(); return false; }
        }
        return pending.get() == 0;
    }

    @Override
    public void close() {
        flush(Duration.ofSeconds(5));
        writer.shutdown();
        try { writer.awaitTermination(5, TimeUnit.SECONDS); }
        catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
        try { if (connection != null) connection.close(); } catch (SQLException exception) {
            logger.log(Level.WARNING, "Could not close database", exception);
        }
    }

    private static String truncate(String value, int maximum) {
        return value.length() <= maximum ? value : value.substring(0, maximum);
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
}
