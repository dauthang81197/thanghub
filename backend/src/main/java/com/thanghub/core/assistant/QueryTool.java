package com.thanghub.core.assistant;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Analysis by SQL, on its own login that can only read the views of schema {@code ai}. The database enforces that;
 * the checks here (one select, rolled back, capped) are the second line. Without a password the tool is absent.
 */
@Component
class QueryTool implements ApplicationRunner {
    private static final Logger LOG = LoggerFactory.getLogger(QueryTool.class);
    static final String ROLE = "thanghub_ro";
    static final int MAX_ROWS = 200;
    private static final int MAX_CHARS = 20_000;
    private static final int TIMEOUT_SECONDS = 5;
    /** The driver stops reading past this, so one huge value cannot fill the app's memory. */
    private static final String MAX_BYTES = "2M";

    private final String password;
    private final DataSource main;
    private final List<AssistantModule> modules;
    private volatile String url;

    QueryTool(@Value("${app.assistant.query-password:}") String password, DataSource main,
            List<AssistantModule> modules) {
        this.password = password;
        this.main = main;
        this.modules = modules;
    }

    /**
     * After the migrations: gives the read-only role its password, which cannot live in a migration. Roles are not
     * part of a database dump, so a restored database gets the role and its grants again here. If this cannot be
     * done the app still starts, only without analysis queries.
     */
    @Override
    public void run(ApplicationArguments args) {
        JdbcTemplate jdbc = new JdbcTemplate(main);
        if (password.isBlank()) {
            disable(jdbc);
            return;
        }
        try (Connection c = main.getConnection()) {
            if (jdbc.queryForObject("select count(*) from pg_roles where rolname = ?", Integer.class, ROLE) == 0) {
                jdbc.execute("create role " + ROLE + " nologin");
            }
            jdbc.execute("alter role " + ROLE + " set default_transaction_read_only = on");
            jdbc.execute("alter role " + ROLE + " set statement_timeout = '" + TIMEOUT_SECONDS + "s'");
            // PostgreSQL logs the text of a failed statement by default; a query may quote notes or amounts.
            jdbc.execute("alter role " + ROLE + " set log_min_error_statement = 'panic'");
            jdbc.execute("grant usage on schema ai to " + ROLE);
            jdbc.execute("grant select on all tables in schema ai to " + ROLE);
            jdbc.execute(jdbc.queryForObject("select format('alter role " + ROLE + " login password %L', ?::text)",
                    String.class, password));
            url = c.getMetaData().getURL();
        } catch (SQLException | DataAccessException e) { // the message could quote the password
            LOG.warn("Analysis queries are off: the read-only role could not be set up ({})",
                    e.getClass().getSimpleName());
        }
    }

    /** Without a configured password, a login set up earlier must stop working. */
    private static void disable(JdbcTemplate jdbc) {
        try {
            jdbc.execute("alter role " + ROLE + " nologin password null");
        } catch (DataAccessException e) {
            LOG.warn("The read-only role could not be disabled ({})", e.getClass().getSimpleName());
        }
    }

    Optional<AssistantTool> tool() {
        if (url == null) {
            return Optional.empty();
        }
        String views = modules.stream().map(AssistantModule::queryViews).filter(v -> !v.isBlank())
                .collect(Collectors.joining("\n"));
        return Optional.of(new AssistantTool.Read("query_data",
                "Chạy một câu SELECT PostgreSQL chỉ đọc để phân tích, khi các công cụ khác không đủ. Tối đa "
                        + MAX_ROWS + " dòng, " + TIMEOUT_SECONDS + " giây. Chỉ có các view:\n" + views,
                List.of(AssistantTool.param("sql*", "Một câu lệnh SELECT hoặc WITH, không có dấu chấm phẩy")),
                in -> query(in.require("sql"))));
    }

    Map<String, Object> query(String raw) {
        String sql = raw.strip().replaceFirst(";\\s*$", "");
        if (sql.contains(";") || !sql.matches("(?is)^(select|with)\\b.*")) {
            throw new ToolError("Chỉ nhận đúng một câu SELECT hoặc WITH");
        }
        Properties login = new Properties();
        login.setProperty("user", ROLE);
        login.setProperty("password", password);
        login.setProperty("maxResultBuffer", MAX_BYTES);
        try (Connection c = DriverManager.getConnection(url, login)) {
            c.setAutoCommit(false);
            c.setReadOnly(true);
            try (PreparedStatement statement = c.prepareStatement(sql)) {
                statement.setQueryTimeout(TIMEOUT_SECONDS);
                statement.setMaxRows(MAX_ROWS + 1);
                try (ResultSet rows = statement.executeQuery()) {
                    return read(rows);
                }
            } finally {
                if (!c.isClosed()) { // the driver drops the connection when a result is too big
                    c.rollback();
                }
            }
        } catch (SQLException e) {
            throw new ToolError("Truy vấn lỗi: " + e.getMessage());
        }
    }

    private static Map<String, Object> read(ResultSet rows) throws SQLException {
        ResultSetMetaData meta = rows.getMetaData();
        List<List<String>> out = new ArrayList<>();
        boolean truncated = false;
        int size = 0;
        while (rows.next()) {
            List<String> row = new ArrayList<>();
            for (int i = 1; i <= meta.getColumnCount(); i++) {
                String value = rows.getString(i);
                size += value == null ? 4 : value.length();
                row.add(value);
            }
            if (out.size() == MAX_ROWS || size > MAX_CHARS) {
                truncated = true;
                break;
            }
            out.add(row);
        }
        List<String> columns = new ArrayList<>();
        for (int i = 1; i <= meta.getColumnCount(); i++) {
            columns.add(meta.getColumnLabel(i));
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("columns", columns);
        result.put("rows", out);
        result.put("truncated", truncated);
        return result;
    }
}
