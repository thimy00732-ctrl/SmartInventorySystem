plugins {
    kotlin("jvm") version "2.2.20"
    kotlin("plugin.serialization") version "2.2.20"
    application
}

group = "com.smartinventory.rag"
version = "0.1.0"

repositories {
    mavenCentral()
}

val ktorVersion = "3.3.1"

dependencies {
    // Ktor Server (Netty nhẹ cho Windows 8GB RAM)
    implementation("io.ktor:ktor-server-core-jvm:$ktorVersion")
    implementation("io.ktor:ktor-server-netty-jvm:$ktorVersion")
    implementation("io.ktor:ktor-server-content-negotiation-jvm:$ktorVersion")
    implementation("io.ktor:ktor-serialization-kotlinx-json-jvm:$ktorVersion")
    implementation("io.ktor:ktor-server-call-logging-jvm:$ktorVersion")
    implementation("io.ktor:ktor-server-status-pages-jvm:$ktorVersion")

    // Ktor Client (gọi Gemini Embedding 2 & Gemini LLM)
    implementation("io.ktor:ktor-client-core-jvm:$ktorVersion")
    implementation("io.ktor:ktor-client-cio-jvm:$ktorVersion")
    implementation("io.ktor:ktor-client-content-negotiation-jvm:$ktorVersion")

    // SQLite JDBC (hỗ trợ load_extension trên Windows)
    implementation("org.xerial:sqlite-jdbc:3.47.1.0")

    // Đọc file PDF theo từng trang
    implementation("org.apache.pdfbox:pdfbox:3.0.3")

    // Logging gọn nhẹ
    implementation("ch.qos.logback:logback-classic:1.5.18")

    // Tests
    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testImplementation("io.ktor:ktor-client-mock-jvm:$ktorVersion")
}

application {
    mainClass.set("io.ktor.server.netty.EngineMain")
    applicationDefaultJvmArgs = listOf(
        "--enable-native-access=ALL-UNNAMED",
        "-Dfile.encoding=UTF-8"
    )
}

kotlin {
    sourceSets.named("test") {
        kotlin.srcDir("../test auto/test unit/sis-rag/src/test/kotlin")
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
    useJUnitPlatform()
}
