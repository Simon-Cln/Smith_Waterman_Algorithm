plugins {
    application
}

group = "io.github.simoncln"
version = "1.0.0"

repositories {
    mavenCentral()
}

application {
    mainClass = "sw.Main"
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 21
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(listOf("-Xlint:all", "-Werror"))
}

testing {
    suites {
        named<JvmTestSuite>("test") {
            useJUnitJupiter("5.11.4")
        }
    }
}

tasks.named<JavaExec>("run") {
    // Lets "./gradlew run" keep the web server in the foreground.
    standardInput = System.`in`
}
