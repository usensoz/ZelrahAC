# Pinned build artifacts

These jars make the Gradle build deterministic when Maven repositories are unavailable. Paper API, PacketEvents, Bungee chat, and annotations are compile-only. Adventure, SQLite JDBC, and MySQL Connector/J are included in the deployable jar. JUnit Platform Standalone is test-only.

PacketEvents itself remains a required external server plugin and is not shaded.
