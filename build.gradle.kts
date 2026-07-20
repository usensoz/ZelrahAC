plugins {
    java
    `maven-publish`
}

group = "dev.zelrah"
version = "1.2.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.codemc.io/repository/maven-releases/")
}

dependencies {
    val offline = file("libs/paper-api-1.21.8.jar").isFile

    if (offline) {
        compileOnly(files("libs/paper-api-1.21.8.jar", "libs/bungeecord-chat-1.21.jar", "libs/annotations-26.0.2.jar"))
        compileOnly(files("libs/packetevents-spigot-2.13.0.jar", "libs/packetevents-api-2.13.0.jar",
            "libs/packetevents-netty-common-2.13.0.jar"))

        implementation(files("libs/adventure-api-4.24.0.jar", "libs/adventure-key-4.24.0.jar",
            "libs/examination-api-1.3.0.jar", "libs/examination-string-1.3.0.jar",
            "libs/adventure-text-minimessage-4.24.0.jar", "libs/adventure-text-serializer-legacy-4.24.0.jar",
            "libs/sqlite-jdbc-3.50.3.0.jar", "libs/mysql-connector-j-9.4.0.jar"))

        testImplementation(files("libs/junit-platform-console-standalone-1.13.4.jar"))
    } else {
        compileOnly("io.papermc.paper:paper-api:1.21.8-R0.1-SNAPSHOT")
        compileOnly("com.github.retrooper:packetevents-spigot:2.13.0")

        implementation("net.kyori:adventure-api:4.24.0")
        implementation("net.kyori:adventure-text-minimessage:4.24.0")
        implementation("net.kyori:adventure-text-serializer-legacy:4.24.0")
        implementation("org.xerial:sqlite-jdbc:3.50.3.0")
        implementation("com.mysql:mysql-connector-j:9.4.0")

        testImplementation("org.junit.jupiter:junit-jupiter:5.13.4")
    }
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
    withSourcesJar()
    withJavadocJar()
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(21)
    options.compilerArgs.addAll(listOf("-Xlint:all", "-parameters"))
}

tasks.processResources {
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}

tasks.jar {
    archiveBaseName.set("ZelrahAC")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(configurations.runtimeClasspath.get().map { if (it.isDirectory) it else zipTree(it) })
    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/versions/9/module-info.class")
    manifest.attributes["Multi-Release"] = "true"
}

tasks.test {
    useJUnitPlatform()
    jvmArgs("-XX:+EnableDynamicAgentLoading")
}

tasks.check {
    dependsOn(tasks.test)
}

publishing {
    publications.create<MavenPublication>("mavenJava") {
        from(components["java"])
    }
}
