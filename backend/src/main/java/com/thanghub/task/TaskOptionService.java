package com.thanghub.task;

import com.thanghub.core.common.UuidV7;
import com.thanghub.core.web.ApiProblem;
import java.util.List;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
class TaskOptionService {
    private static final int MAX_NAME = 50;
    /** Columns whose values are created by typing a new name. */
    private static final Set<String> OPEN = Set.of("tags", "type");
    private static final List<String> COLORS = List.of("purple", "blue", "green", "amber", "pink", "gray");

    record Added(TaskOption option, boolean created) {}

    private final TaskOptionRepository options;

    TaskOptionService(TaskOptionRepository options) {
        this.options = options;
    }

    List<TaskOption> list() {
        return options.findAllByOrderByPropertyAscPositionAsc();
    }

    /**
     * The value of that name, created when the column has none. Not transactional on purpose: when two
     * requests add the same name, the loser's insert fails alone and it can read the winner's row.
     */
    Added add(String property, String rawName) {
        if (property == null || !OPEN.contains(property)) {
            throw ApiProblem.badRequest("property", "Cột này chưa thêm được giá trị");
        }
        String name = rawName == null ? "" : rawName.replaceAll("(?U)\\s+", " ").strip();
        if (name.isEmpty()) {
            throw ApiProblem.badRequest("name", "Tên không được để trống");
        }
        if (name.length() > MAX_NAME) {
            throw ApiProblem.badRequest("name", "Tên tối đa " + MAX_NAME + " ký tự");
        }
        var existing = options.findFirstByPropertyAndNameIgnoreCase(property, name);
        if (existing.isPresent()) {
            return new Added(existing.get(), false);
        }
        List<TaskOption> siblings = options.findByPropertyOrderByPositionAsc(property);
        int position = siblings.isEmpty() ? 1 : siblings.getLast().getPosition() + 1;
        try {
            return new Added(options.saveAndFlush(new TaskOption(
                    UuidV7.next(), property, name, COLORS.get(siblings.size() % COLORS.size()), position)), true);
        } catch (DataIntegrityViolationException e) {
            return new Added(options.findFirstByPropertyAndNameIgnoreCase(property, name).orElseThrow(() -> e), false);
        }
    }
}
