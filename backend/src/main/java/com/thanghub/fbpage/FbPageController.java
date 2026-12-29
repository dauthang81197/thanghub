package com.thanghub.fbpage;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/fbpage/pages")
class FbPageController {
    private final FbPageService service;

    FbPageController(FbPageService service) {
        this.service = service;
    }

    @GetMapping
    List<FbPageService.FbPage> list() {
        return service.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    FbPageService.FbPage add(@RequestBody FbPageService.FbPage body) {
        return service.add(body);
    }

    @PutMapping("/{id}")
    FbPageService.FbPage update(@PathVariable UUID id, @RequestBody FbPageService.FbPage body) {
        return service.update(id, body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}
