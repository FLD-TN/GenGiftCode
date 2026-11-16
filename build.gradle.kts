plugins {
    java
}

group = "com.dex"
version = "0.1.0"

java {
    toolchain.languageVersion = JavaLanguageVersion.of(21)
}

repositories {
    mavenLocal()
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.extendedclip.com/releases/")
}

// GenCore tab (Java 21, Paper 1.21.11 API): loaded only when GenCore is on the server
val gencore: SourceSet by sourceSets.creating {
    compileClasspath += sourceSets.main.get().output
}

dependencies {
    // main code: Paper 1.20.1 API, Java 17 bytecode -> runs on Paper / Purpur 1.20.1 .. 1.21.11
    compileOnly("io.papermc.paper:paper-api:1.20.1-R0.1-SNAPSHOT")
    compileOnly("me.clip:placeholderapi:2.11.6")

    "gencoreCompileOnly"("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    "gencoreCompileOnly"("com.dex:gencore:0.3.0") { isTransitive = false }

    testImplementation("io.papermc.paper:paper-api:1.20.1-R0.1-SNAPSHOT")
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.release = 17
}

tasks.named<JavaCompile>("compileGencoreJava") {
    options.release = 21
}

tasks.processResources {
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}

tasks.test {
    useJUnitPlatform()
}

tasks.jar {
    archiveFileName = "GenGiftCode-${project.version}.jar"
    from(gencore.output)
}
