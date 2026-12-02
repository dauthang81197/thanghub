package com.thanghub.core.category;

import com.thanghub.core.common.UuidV7;
import com.thanghub.core.web.ApiProblem;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The public face of categories: other modules look categories up here, never in the table. */
@Service
public class CategoryService {
    static final int MAX_NAME = 100;

    private final CategoryRepository categories;
    private final Clock clock;

    CategoryService(CategoryRepository categories, Clock clock) {
        this.categories = categories;
        this.clock = clock;
    }

    public List<Category> list() {
        return categories.findAllByOrderByNameAsc();
    }

    public Optional<Category> find(UUID id) {
        return categories.findById(id);
    }

    public Category create(String rawName) {
        String name = validName(rawName);
        if (categories.existsByNameIgnoreCase(name)) {
            throw duplicate(name);
        }
        return save(new Category(UuidV7.next(), name, Instant.now(clock)), name);
    }

    @Transactional
    public Category rename(UUID id, String rawName) {
        String name = validName(rawName);
        Category category = require(id);
        if (categories.existsOtherByNameIgnoreCase(name, id)) {
            throw duplicate(name);
        }
        category.rename(name);
        return save(category, name);
    }

    @Transactional
    public Category setArchived(UUID id, boolean archived) {
        Category category = require(id);
        category.setArchived(archived);
        return categories.save(category);
    }

    private Category require(UUID id) {
        return categories.findById(id).orElseThrow(() -> ApiProblem.notFound("Danh mục không tồn tại"));
    }

    private static String validName(String rawName) {
        String name = rawName == null ? "" : rawName.trim();
        if (name.isEmpty()) {
            throw ApiProblem.badRequest("name", "Tên danh mục không được để trống");
        }
        if (name.length() > MAX_NAME) {
            throw ApiProblem.badRequest("name", "Tên danh mục tối đa " + MAX_NAME + " ký tự");
        }
        return name;
    }

    private Category save(Category category, String name) {
        try {
            return categories.saveAndFlush(category);
        } catch (DataIntegrityViolationException e) { // two requests with the same name at once
            throw duplicate(name);
        }
    }

    private static RuntimeException duplicate(String name) {
        return ApiProblem.conflict("name", "Đã có danh mục tên \"" + name + "\"");
    }
}
