package com.thanghub.fbpage;

import com.thanghub.core.common.UuidV7;
import com.thanghub.core.fbpage.FbPageLinks;
import com.thanghub.core.web.ApiProblem;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The Facebook pages the owner looks after. */
@Service
class FbPageService implements FbPageLinks {
    private static final Pattern SCHEME = Pattern.compile("^[a-zA-Z][a-zA-Z0-9+.-]*:");
    private static final Pattern WEB = Pattern.compile("^(?i)https?://.+");

    record FbPage(UUID id, String name, String url, String note, Instant createdAt) {}

    private static final RowMapper<FbPage> PAGE = (r, i) -> new FbPage(r.getObject("id", UUID.class),
            r.getString("name"), r.getString("url"), r.getString("note"), r.getTimestamp("created_at").toInstant());

    private final JdbcTemplate jdbc;
    private final Clock clock;

    FbPageService(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    List<FbPage> list() {
        return jdbc.query("select * from fb_page order by created_at, id", PAGE);
    }

    @Transactional
    FbPage add(FbPage body) {
        UUID id = UuidV7.next();
        String name = name(body.name());
        try {
            jdbc.update("insert into fb_page (id, name, url, note, created_at) values (?, ?, ?, ?, ?)", id, name,
                    url(body.url()), optional(body.note(), "note", "Ghi chú", 5000), Timestamp.from(Instant.now(clock)));
        } catch (DuplicateKeyException e) {
            throw nameTaken(name);
        }
        return one(id);
    }

    @Transactional
    FbPage update(UUID id, FbPage body) {
        String name = name(body.name());
        try {
            found(jdbc.update("update fb_page set name = ?, url = ?, note = ? where id = ?",
                    name, url(body.url()), optional(body.note(), "note", "Ghi chú", 5000), id));
        } catch (DuplicateKeyException e) {
            throw nameTaken(name);
        }
        return one(id);
    }

    /** Its tasks stay, out of any page. */
    void delete(UUID id) {
        found(jdbc.update("delete from fb_page where id = ?", id));
    }

    @Override
    public boolean fbPageExists(UUID id) {
        return !jdbc.queryForList("select id from fb_page where id = ?", id).isEmpty();
    }

    private FbPage one(UUID id) {
        return jdbc.query("select * from fb_page where id = ?", PAGE, id).stream().findFirst().orElseThrow(FbPageService::gone);
    }

    private static void found(int rows) {
        if (rows == 0) {
            throw gone();
        }
    }

    private static RuntimeException gone() {
        return ApiProblem.notFound("Page không còn tồn tại");
    }

    private static RuntimeException nameTaken(String name) {
        return ApiProblem.conflict("name", "Đã có page tên \"" + name + "\"");
    }

    private static String name(String raw) {
        String name = optional(raw, "name", "Tên page", 100);
        if (name == null) {
            throw ApiProblem.badRequest("name", "Tên page không được để trống");
        }
        return name;
    }

    /** A web address only, as it is shown as a link; one typed without a scheme gets https. */
    private static String url(String raw) {
        String url = optional(raw, "url", "Link", 500);
        if (url == null) {
            return null;
        }
        if (!SCHEME.matcher(url).find()) {
            url = "https://" + url;
        }
        if (!WEB.matcher(url).matches() || url.length() > 500) {
            throw ApiProblem.badRequest("url", "Link phải là địa chỉ web, ví dụ facebook.com/ten-page");
        }
        return url;
    }

    private static String optional(String raw, String field, String label, int max) {
        String text = raw == null ? "" : raw.strip();
        if (text.length() > max) {
            throw ApiProblem.badRequest(field, label + " tối đa " + max + " ký tự");
        }
        return text.isEmpty() ? null : text;
    }
}
