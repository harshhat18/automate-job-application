package com.jobautomation.runner;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import org.sqlite.SQLiteDataSource;

class OldDataImportTest {

    @TempDir Path dir;

    static SQLiteDataSource database(Path file, String... statements) throws Exception {
        SQLiteDataSource source = new SQLiteDataSource();
        source.setUrl("jdbc:sqlite:" + file);
        String schema = new String(OldDataImportTest.class.getResourceAsStream("/db/migration/V1__tables.sql").readAllBytes());
        try (Connection c = source.getConnection(); Statement s = c.createStatement()) {
            for (String statement : schema.replaceAll("(?m)^--.*$", "").split(";")) {
                if (!statement.isBlank()) {
                    s.execute(statement);
                }
            }
            for (String statement : statements) {
                s.execute(statement);
            }
        }
        return source;
    }

    @Test
    void copiesDataAndFilesOnceButNeverWaitingTasks() throws Exception {
        Path old = Files.createDirectories(dir.resolve("old/resume")).getParent();
        Files.writeString(old.resolve("resume/resume.pdf"), "made-up");
        database(old.resolve("app.db"),
                "INSERT INTO jobs(id, company, title) VALUES(5, 'Acme', 'Engineer')",
                "INSERT INTO kv VALUES('resume_master', 'Java developer')",
                "INSERT INTO tasks(type, job_id) VALUES('apply_submit', 5)");
        Path fresh = Files.createDirectories(dir.resolve("new"));
        SQLiteDataSource target = database(fresh.resolve("app.db"));
        OldDataImport importer = new OldDataImport(target, old.toString(), fresh.toString());

        importer.run(new DefaultApplicationArguments());
        importer.run(new DefaultApplicationArguments()); // a second run changes nothing

        JdbcTemplate sql = new JdbcTemplate(target);
        assertThat(sql.queryForObject("SELECT company FROM jobs WHERE id = 5", String.class)).isEqualTo("Acme");
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM jobs", Integer.class)).isEqualTo(1);
        assertThat(sql.queryForObject("SELECT COUNT(*) FROM tasks", Integer.class)).isZero();
        assertThat(fresh.resolve("resume/resume.pdf")).hasContent("made-up");
    }
}
