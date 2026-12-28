package com.jobautomation.runner;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.sqlite.SQLiteConfig;

/**
 * One-time copy of the first version\x27s data. Runs only when started with --app.import-from=(old data folder).
 * The old database is opened read-only. Waiting tasks are NOT copied, so nothing gets sent by this app on its own.
 */
@Component
@ConditionalOnProperty("app.import-from")
class OldDataImport implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(OldDataImport.class);
    private static final List<String> TABLES = List.of(
            "kv", "answers", "companies", "jobs", "applications", "research", "tailored", "outreach", "api_usage");

    private final DataSource target;
    private final Path from;
    private final Path to;

    OldDataImport(DataSource target, @Value("${app.import-from}") String from, @Value("${app.data-dir}") String to) {
        // Taken as text: Spring cannot turn a "../folder" value into a Path by itself.
        this.target = target;
        this.from = Path.of(from);
        this.to = Path.of(to);
    }

    @Override
    public void run(ApplicationArguments args) throws SQLException, IOException {
        Path oldDb = from.resolve("app.db");
        if (!Files.exists(oldDb)) {
            throw new IllegalStateException("no app.db in " + from.toAbsolutePath());
        }
        Map<String, Integer> copied = copyTables(oldDb);
        if (copied == null) {
            log.info("import skipped: this database already has data");
            return;
        }
        copyFolder("resume");
        copyFolder("jobs");
        log.info("imported rows: {}", copied);
    }

    /** Returns rows copied per table, or null if the new database is not empty. All or nothing. */
    private Map<String, Integer> copyTables(Path oldDb) throws SQLException {
        SQLiteConfig readOnly = new SQLiteConfig();
        readOnly.setReadOnly(true);
        try (Connection source = readOnly.createConnection("jdbc:sqlite:" + oldDb);
                Connection destination = target.getConnection()) {
            for (String table : TABLES) {
                try (Statement s = destination.createStatement(); ResultSet r = s.executeQuery("SELECT 1 FROM " + table)) {
                    if (r.next()) {
                        return null;
                    }
                }
            }
            destination.setAutoCommit(false);
            try {
                Map<String, Integer> copied = new LinkedHashMap<>();
                for (String table : TABLES) {
                    copied.put(table, copy(source, destination, table));
                }
                destination.commit();
                return copied;
            } catch (SQLException e) {
                destination.rollback();
                throw e;
            } finally {
                destination.setAutoCommit(true);
            }
        }
    }

    // Table and column names come from the two databases\x27 own definitions, never from a request.
    private static int copy(Connection source, Connection destination, String table) throws SQLException {
        try (Statement s = source.createStatement(); ResultSet rows = s.executeQuery("SELECT * FROM " + table)) {
            List<String> columns = new ArrayList<>();
            for (int i = 1; i <= rows.getMetaData().getColumnCount(); i++) {
                columns.add(rows.getMetaData().getColumnName(i));
            }
            String sql = "INSERT INTO " + table + "(" + String.join(",", columns) + ") VALUES("
                    + String.join(",", columns.stream().map(c -> "?").toList()) + ")";
            int count = 0;
            try (PreparedStatement insert = destination.prepareStatement(sql)) {
                while (rows.next()) {
                    for (int i = 1; i <= columns.size(); i++) {
                        insert.setObject(i, rows.getObject(i));
                    }
                    count += insert.executeUpdate();
                }
            }
            return count;
        }
    }

    private void copyFolder(String name) throws IOException {
        Path source = from.resolve(name);
        if (!Files.isDirectory(source)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(source)) {
            for (Path path : paths.toList()) {
                Path destination = to.resolve(name).resolve(source.relativize(path).toString());
                if (Files.isDirectory(path)) {
                    Files.createDirectories(destination);
                } else if (!Files.exists(destination)) {
                    Files.copy(path, destination);
                }
            }
        }
    }
}
