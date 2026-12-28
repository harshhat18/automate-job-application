package com.jobautomation.runner;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** The app must start with a relative "../" folder, which is how it is run from the backend folder. */
@SpringBootTest(properties = {"app.import-from=target/../target/old-data", "app.data-dir=target/../target/import-test"})
class ImportStartupTest {

    static {
        // Runs before Spring starts: an empty old database with the right tables.
        try {
            Path folder = Files.createDirectories(Path.of("target/old-data"));
            Files.deleteIfExists(folder.resolve("app.db"));
            OldDataImportTest.database(folder.resolve("app.db"));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void startsAndImports() {
    }
}
