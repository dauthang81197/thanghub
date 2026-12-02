package com.thanghub.core.category;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/categories")
class CategoryController {
    record CategoryView(UUID id, String name, boolean archived) {
        static CategoryView of(Category c) { return new CategoryView(c.getId(), c.getName(), c.isArchived()); }
    }

    record CreateCategory(String name) {}

    record RenameCategory(String name) {}

    private final CategoryService service;

    CategoryController(CategoryService service) {
        this.service = service;
    }

    @GetMapping
    List<CategoryView> list() {
        return service.list().stream().map(CategoryView::of).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    CategoryView create(@RequestBody CreateCategory body) {
        return CategoryView.of(service.create(body.name()));
    }

    @PatchMapping("/{id}")
    CategoryView rename(@PathVariable UUID id, @RequestBody RenameCategory body) {
        return CategoryView.of(service.rename(id, body.name()));
    }

    @PostMapping("/{id}/archive")
    CategoryView archive(@PathVariable UUID id) {
        return CategoryView.of(service.setArchived(id, true));
    }

    @PostMapping("/{id}/unarchive")
    CategoryView unarchive(@PathVariable UUID id) {
        return CategoryView.of(service.setArchived(id, false));
    }
}
