plugins {
    java
}

group = "dev.swapshare"
version = "1.0.0"

repositories {
    maven("https://repo.papermc.io/repository/maven-public/") { name = "papermc" }
    mavenCentral()
}

dependencies {
    // Paper 26.1.2 stable API; Paper 26.1+ requires Java 25.
    compileOnly("io.papermc.paper:paper-api:26.1.2.build.74-stable")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(25)
}

 tasks.jar {
    archiveBaseName.set("SwapShare")
    archiveVersion.set("1.0.0")
}
