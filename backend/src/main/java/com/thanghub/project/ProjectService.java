package com.thanghub.project;

import com.thanghub.core.common.UuidV7;
import com.thanghub.core.project.ProjectLinks;
import com.thanghub.core.web.ApiProblem;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Projects and what each holds: strategies, goals under them, and noted accounts. */
@Service
class ProjectService implements ProjectLinks {
    private static final int MAX_NAME = 100;
    private static final int MAX_TITLE = 200;
    private static final int MAX_LONG = 5000;

    record Project(UUID id, String name, String description, Instant createdAt) {}

    record Strategy(UUID id, UUID projectId, String title, String description) {}

    record Goal(UUID id, UUID projectId, UUID strategyId, String title, String description, String dueDate) {}

    record Account(UUID id, UUID projectId, String name, String url, String username, String password, String note) {}

    private static final RowMapper<Project> PROJECT = (r, i) -> new Project(id(r, "id"), r.getString("name"),
            r.getString("description"), r.getTimestamp("created_at").toInstant());
    private static final RowMapper<Strategy> STRATEGY = (r, i) ->
            new Strategy(id(r, "id"), id(r, "project_id"), r.getString("title"), r.getString("description"));
    private static final RowMapper<Goal> GOAL = (r, i) -> new Goal(id(r, "id"), id(r, "project_id"),
            id(r, "strategy_id"), r.getString("title"), r.getString("description"), r.getString("due_date"));
    private static final RowMapper<Account> ACCOUNT = (r, i) -> new Account(id(r, "id"), id(r, "project_id"),
            r.getString("name"), r.getString("url"), r.getString("username"), r.getString("password"), r.getString("note"));

    private final JdbcTemplate jdbc;
    private final Clock clock;

    ProjectService(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    List<Project> projects() {
        return jdbc.query("select * from prj_project order by created_at, id", PROJECT);
    }

    @Transactional
    Project addProject(Project body) {
        UUID id = UuidV7.next();
        String name = required(body.name(), "name", "Tên dự án", MAX_NAME);
        try {
            jdbc.update("insert into prj_project (id, name, description, created_at) values (?, ?, ?, ?)",
                    id, name, optional(body.description(), "description", "Mô tả", MAX_LONG), now());
        } catch (DuplicateKeyException e) {
            throw nameTaken(name);
        }
        return project(id);
    }

    @Transactional
    Project updateProject(UUID id, Project body) {
        String name = required(body.name(), "name", "Tên dự án", MAX_NAME);
        try {
            found(jdbc.update("update prj_project set name = ?, description = ? where id = ?",
                    name, optional(body.description(), "description", "Mô tả", MAX_LONG), id), "Dự án");
        } catch (DuplicateKeyException e) {
            throw nameTaken(name);
        }
        return project(id);
    }

    /** Its strategies, goals and accounts go with it; its tasks stay, out of any project. */
    void deleteProject(UUID id) {
        found(jdbc.update("delete from prj_project where id = ?", id), "Dự án");
    }

    List<Strategy> strategies(UUID projectId) {
        return list("prj_strategy", projectId, STRATEGY);
    }

    @Transactional
    Strategy addStrategy(Strategy body) {
        UUID project = holdProject(body.projectId());
        UUID id = UuidV7.next();
        jdbc.update("insert into prj_strategy (id, project_id, title, description, created_at) values (?, ?, ?, ?, ?)",
                id, project, required(body.title(), "title", "Tên chiến lược", MAX_TITLE),
                optional(body.description(), "description", "Mô tả", MAX_LONG), now());
        return one("prj_strategy", id, STRATEGY, "Chiến lược");
    }

    @Transactional
    Strategy updateStrategy(UUID id, Strategy body) {
        found(jdbc.update("update prj_strategy set title = ?, description = ? where id = ?",
                required(body.title(), "title", "Tên chiến lược", MAX_TITLE),
                optional(body.description(), "description", "Mô tả", MAX_LONG), id), "Chiến lược");
        return one("prj_strategy", id, STRATEGY, "Chiến lược");
    }

    /** Its goals stay, under no strategy. */
    void deleteStrategy(UUID id) {
        found(jdbc.update("delete from prj_strategy where id = ?", id), "Chiến lược");
    }

    List<Goal> goals(UUID projectId) {
        return list("prj_goal", projectId, GOAL);
    }

    @Transactional
    Goal addGoal(Goal body) {
        UUID project = holdProject(body.projectId());
        UUID id = UuidV7.next();
        jdbc.update("insert into prj_goal (id, project_id, strategy_id, title, description, due_date, created_at)"
                        + " values (?, ?, ?, ?, ?, ?, ?)",
                id, project, strategyOf(project, body.strategyId()),
                required(body.title(), "title", "Tên mục tiêu", MAX_TITLE),
                optional(body.description(), "description", "Mô tả", MAX_LONG), day(body.dueDate()), now());
        return one("prj_goal", id, GOAL, "Mục tiêu");
    }

    @Transactional
    Goal updateGoal(UUID id, Goal body) {
        UUID project = one("prj_goal", id, GOAL, "Mục tiêu").projectId(); // a goal never changes project
        found(jdbc.update("update prj_goal set strategy_id = ?, title = ?, description = ?, due_date = ? where id = ?",
                strategyOf(project, body.strategyId()), required(body.title(), "title", "Tên mục tiêu", MAX_TITLE),
                optional(body.description(), "description", "Mô tả", MAX_LONG), day(body.dueDate()), id), "Mục tiêu");
        return one("prj_goal", id, GOAL, "Mục tiêu");
    }

    void deleteGoal(UUID id) {
        found(jdbc.update("delete from prj_goal where id = ?", id), "Mục tiêu");
    }

    List<Account> accounts(UUID projectId) {
        return list("prj_account", projectId, ACCOUNT);
    }

    @Transactional
    Account addAccount(Account body) {
        UUID project = holdProject(body.projectId());
        UUID id = UuidV7.next();
        jdbc.update("insert into prj_account (id, project_id, name, url, username, password, note, created_at)"
                        + " values (?, ?, ?, ?, ?, ?, ?, ?)",
                id, project, required(body.name(), "name", "Tên tài khoản", MAX_NAME),
                optional(body.url(), "url", "Link", 500), optional(body.username(), "username", "Tên đăng nhập", 200),
                secret(body.password()), optional(body.note(), "note", "Ghi chú", MAX_LONG), now());
        return one("prj_account", id, ACCOUNT, "Tài khoản");
    }

    @Transactional
    Account updateAccount(UUID id, Account body) {
        found(jdbc.update("update prj_account set name = ?, url = ?, username = ?, password = ?, note = ? where id = ?",
                required(body.name(), "name", "Tên tài khoản", MAX_NAME), optional(body.url(), "url", "Link", 500),
                optional(body.username(), "username", "Tên đăng nhập", 200), secret(body.password()),
                optional(body.note(), "note", "Ghi chú", MAX_LONG), id), "Tài khoản");
        return one("prj_account", id, ACCOUNT, "Tài khoản");
    }

    void deleteAccount(UUID id) {
        found(jdbc.update("delete from prj_account where id = ?", id), "Tài khoản");
    }

    @Override
    public boolean projectExists(UUID id) {
        return !jdbc.queryForList("select id from prj_project where id = ?", id).isEmpty();
    }

    @Override
    public Optional<UUID> projectOfGoal(UUID goalId) {
        return jdbc.queryForList("select project_id from prj_goal where id = ?", UUID.class, goalId).stream().findFirst();
    }

    @Override
    public Optional<UUID> projectOfAccount(UUID accountId) {
        return jdbc.queryForList("select project_id from prj_account where id = ?", UUID.class, accountId)
                .stream().findFirst();
    }

    private Project project(UUID id) {
        return one("prj_project", id, PROJECT, "Dự án");
    }

    /** Everything of one project, or of all of them; {@code table} is a name written in this class. */
    private <T> List<T> list(String table, UUID projectId, RowMapper<T> mapper) {
        return projectId == null
                ? jdbc.query("select * from " + table + " order by created_at, id", mapper)
                : jdbc.query("select * from " + table + " where project_id = ? order by created_at, id", mapper, projectId);
    }

    private <T> T one(String table, UUID id, RowMapper<T> mapper, String what) {
        return jdbc.query("select * from " + table + " where id = ?", mapper, id).stream().findFirst()
                .orElseThrow(() -> gone(what));
    }

    /** The project, kept from being deleted until the running transaction ends. */
    private UUID holdProject(UUID id) {
        if (id == null || jdbc.queryForList("select id from prj_project where id = ? for key share", id).isEmpty()) {
            throw gone("Dự án");
        }
        return id;
    }

    private UUID strategyOf(UUID project, UUID strategy) {
        if (strategy != null && jdbc.queryForList(
                "select id from prj_strategy where id = ? and project_id = ? for key share", strategy, project).isEmpty()) {
            throw ApiProblem.badRequest("strategyId", "Chiến lược này không thuộc dự án");
        }
        return strategy;
    }

    private Timestamp now() {
        return Timestamp.from(Instant.now(clock));
    }

    private static void found(int rows, String what) {
        if (rows == 0) {
            throw gone(what);
        }
    }

    private static RuntimeException gone(String what) {
        return ApiProblem.notFound(what + " không còn tồn tại");
    }

    private static RuntimeException nameTaken(String name) {
        return ApiProblem.conflict("name", "Đã có dự án tên \"" + name + "\"");
    }

    private static String required(String raw, String field, String label, int max) {
        String text = optional(raw, field, label, max);
        if (text == null) {
            throw ApiProblem.badRequest(field, label + " không được để trống");
        }
        return text;
    }

    private static String optional(String raw, String field, String label, int max) {
        String text = raw == null ? "" : raw.strip();
        if (text.length() > max) {
            throw ApiProblem.badRequest(field, label + " tối đa " + max + " ký tự");
        }
        return text.isEmpty() ? null : text;
    }

    /** A password is kept exactly as typed, spaces included. */
    private static String secret(String raw) {
        if (raw != null && raw.length() > 500) {
            throw ApiProblem.badRequest("password", "Mật khẩu tối đa 500 ký tự");
        }
        return raw == null || raw.isEmpty() ? null : raw;
    }

    private static Date day(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            LocalDate day = LocalDate.parse(raw);
            if (day.getYear() < 1900 || day.getYear() > 9999) {
                throw ApiProblem.badRequest("dueDate", "Ngày không hợp lệ");
            }
            return Date.valueOf(day);
        } catch (DateTimeParseException e) {
            throw ApiProblem.badRequest("dueDate", "Ngày không hợp lệ");
        }
    }

    private static UUID id(ResultSet row, String column) throws SQLException {
        return row.getObject(column, UUID.class);
    }
}
