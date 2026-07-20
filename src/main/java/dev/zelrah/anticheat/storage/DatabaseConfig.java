package dev.zelrah.anticheat.storage;

public record DatabaseConfig(Type type, String host, int port, String database, String username,
                             String password, boolean useSsl) {
    public enum Type { SQLITE, MYSQL }

    public String jdbcUrl(String sqlitePath) {
        if (type == Type.SQLITE) return "jdbc:sqlite:" + sqlitePath;
        return "jdbc:mysql://" + host + ':' + port + '/' + database
                + "?useSSL=" + useSsl + "&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    }
}
