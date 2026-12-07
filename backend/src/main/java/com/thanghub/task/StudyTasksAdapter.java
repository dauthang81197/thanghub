package com.thanghub.task;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.thanghub.core.study.StudyTasks;
import java.time.LocalDate;
import java.util.UUID;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
class StudyTasksAdapter implements StudyTasks {
    private final TaskService tasks;

    StudyTasksAdapter(TaskService tasks) {
        this.tasks = tasks;
    }

    @Override
    public UUID create(String title, String description, LocalDate due) {
        JsonNodeFactory f = JsonNodeFactory.instance;
        ObjectNode body = f.objectNode().put("title", title);
        body.set("due", f.objectNode().put("date", due.toString()).putNull("time"));
        UUID id = tasks.create(body).getId();
        if (description != null) {
            try {
                tasks.update(id, f.objectNode().put("description", description));
            } catch (RuntimeException e) {
                // the task exists and the caller must keep its id; only the pointer back to the lesson is missing
                LoggerFactory.getLogger(StudyTasksAdapter.class).warn("Study task description not saved");
            }
        }
        return id;
    }

    @Override
    public boolean complete(UUID taskId) {
        return tasks.complete(taskId);
    }
}
