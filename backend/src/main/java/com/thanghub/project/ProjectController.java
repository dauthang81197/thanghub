package com.thanghub.project;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/project")
class ProjectController {
    private final ProjectService service;

    ProjectController(ProjectService service) {
        this.service = service;
    }

    @GetMapping("/projects")
    List<ProjectService.Project> projects() {
        return service.projects();
    }

    @PostMapping("/projects")
    @ResponseStatus(HttpStatus.CREATED)
    ProjectService.Project addProject(@RequestBody ProjectService.Project body) {
        return service.addProject(body);
    }

    @PutMapping("/projects/{id}")
    ProjectService.Project updateProject(@PathVariable UUID id, @RequestBody ProjectService.Project body) {
        return service.updateProject(id, body);
    }

    @DeleteMapping("/projects/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteProject(@PathVariable UUID id) {
        service.deleteProject(id);
    }

    @GetMapping("/strategies")
    List<ProjectService.Strategy> strategies(@RequestParam(required = false) UUID project) {
        return service.strategies(project);
    }

    @PostMapping("/strategies")
    @ResponseStatus(HttpStatus.CREATED)
    ProjectService.Strategy addStrategy(@RequestBody ProjectService.Strategy body) {
        return service.addStrategy(body);
    }

    @PutMapping("/strategies/{id}")
    ProjectService.Strategy updateStrategy(@PathVariable UUID id, @RequestBody ProjectService.Strategy body) {
        return service.updateStrategy(id, body);
    }

    @DeleteMapping("/strategies/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteStrategy(@PathVariable UUID id) {
        service.deleteStrategy(id);
    }

    @GetMapping("/goals")
    List<ProjectService.Goal> goals(@RequestParam(required = false) UUID project) {
        return service.goals(project);
    }

    @PostMapping("/goals")
    @ResponseStatus(HttpStatus.CREATED)
    ProjectService.Goal addGoal(@RequestBody ProjectService.Goal body) {
        return service.addGoal(body);
    }

    @PutMapping("/goals/{id}")
    ProjectService.Goal updateGoal(@PathVariable UUID id, @RequestBody ProjectService.Goal body) {
        return service.updateGoal(id, body);
    }

    @DeleteMapping("/goals/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteGoal(@PathVariable UUID id) {
        service.deleteGoal(id);
    }

    @GetMapping("/accounts")
    List<ProjectService.Account> accounts(@RequestParam(required = false) UUID project) {
        return service.accounts(project);
    }

    @PostMapping("/accounts")
    @ResponseStatus(HttpStatus.CREATED)
    ProjectService.Account addAccount(@RequestBody ProjectService.Account body) {
        return service.addAccount(body);
    }

    @PutMapping("/accounts/{id}")
    ProjectService.Account updateAccount(@PathVariable UUID id, @RequestBody ProjectService.Account body) {
        return service.updateAccount(id, body);
    }

    @DeleteMapping("/accounts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteAccount(@PathVariable UUID id) {
        service.deleteAccount(id);
    }
}
