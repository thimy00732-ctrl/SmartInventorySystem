
plugins {
    kotlin("jvm") version "2.2.20"
    kotlin("plugin.serialization") version "2.2.20"
    id("io.ktor.plugin") version "3.3.1"
}

group = "com.sis"
version = "1.0.0"

application {
    mainClass.set("io.ktor.server.netty.EngineMain")
}

repositories {
    mavenCentral()
}

dependencies {
    // Ktor server
    implementation("io.ktor:ktor-server-core-jvm:3.3.1")
    implementation("io.ktor:ktor-server-netty-jvm:3.3.1")
    implementation("io.ktor:ktor-server-content-negotiation-jvm:3.3.1")
    implementation("io.ktor:ktor-serialization-kotlinx-json-jvm:3.3.1")
    implementation("io.ktor:ktor-server-cors-jvm:3.3.1")
    implementation("io.ktor:ktor-server-auth-jvm:3.3.1")
    implementation("io.ktor:ktor-server-auth-jwt-jvm:3.3.1")
    implementation("io.ktor:ktor-client-cio-jvm:3.3.1")
    implementation("io.ktor:ktor-client-content-negotiation-jvm:3.3.1")
    implementation("io.ktor:ktor-serialization-kotlinx-json-jvm:3.3.1")

    // Report export
    implementation("org.apache.poi:poi-ooxml:5.2.5")
    implementation("com.github.librepdf:openpdf:1.3.30")

    // Status
    implementation("io.ktor:ktor-server-status-pages-jvm:3.3.1")

    // MySQL/MariaDB connection
    implementation("com.zaxxer:HikariCP:6.3.0")
    implementation("com.mysql:mysql-connector-j:9.4.0")
    testImplementation("org.mariadb.jdbc:mariadb-java-client:3.5.1")

    // JWT & Security
    implementation("com.auth0:java-jwt:4.4.0")
    implementation("at.favre.lib:bcrypt:0.9.0")

    // Logging
    implementation("ch.qos.logback:logback-classic:1.5.18")

    // Testing
    testImplementation(kotlin("test"))
    testImplementation("io.ktor:ktor-server-test-host-jvm:3.3.1")
    testImplementation("io.ktor:ktor-client-mock-jvm:3.3.1")
    testImplementation("io.mockk:mockk:1.14.5")
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testImplementation("com.auth0:java-jwt:4.4.0")
}

kotlin {
    sourceSets.named("test") {
        kotlin.srcDir("../test auto/test unit/sis-backend/src/test/kotlin")
    }
    jvmToolchain(25)
    compilerOptions {
        jvmTarget.set(
            org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_24
        )
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(24)
}

tasks.test {
    useJUnitPlatform {
        excludeTags("database")
    }
}

val integrationTest by tasks.registering(org.gradle.api.tasks.testing.Test::class) {
    description = "Runs tests that connect to the isolated warehouse_test database."
    group = "verification"
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    useJUnitPlatform {
        includeTags("database")
    }
    shouldRunAfter(tasks.test)
}
