# Smith-Waterman

Java 21, Gradle, no runtime dependency. Local sequence alignment with a CLI and a small web UI.

## Commands

- `./gradlew build` compiles with `-Xlint:all -Werror` and runs every test. Run it before saying a change is done.
- `./gradlew test --tests 'sw.SmithWatermanTest'` runs one class.
- `./gradlew run` starts the UI on http://localhost:8080; `./gradlew run --args="align ACGT ACGA"` runs the CLI.

Gradle needs a JDK 21 or newer in `JAVA_HOME`.

## Layout

- `src/main/java/sw/SmithWaterman.java` is the algorithm. It is pure: no I/O, no printing.
- `ScoringScheme`, `Alignment`, `Sequences` hold the scores, the result and input validation.
- `FastaParser` reads sequences, `Main` is the CLI, `WebServer` is the HTTP layer.
- `src/main/resources/web/index.html` is the whole front end: one file, no build step, no library.
- `docs/SPEC.md` lists the requirements.

## Rules

- Spec first. A behaviour change starts in `docs/SPEC.md`, then a test tagged with the requirement ID, then the code.
- Keep the algorithm free of I/O so it stays testable; display belongs in `Main` or the page.
- `SmithWatermanTest.randomInputsSatisfyTheInvariants` compares the result with a brute-force oracle. Keep it passing rather than loosening it; if it fails the algorithm is wrong.
- No new dependency without asking. The JSON is written by hand on purpose.
- The page builds the DOM with `textContent`, never `innerHTML`.
- The server listens on loopback only. Keep the input size limits in `WebServer`.
