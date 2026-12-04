package com.thanghub.task;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** One value of a choice column. {@code done} marks a status that means the task is finished. */
@Entity
@Table(name = "task_option")
public class TaskOption {
    @Id
    private UUID id;

    @Column(nullable = false, length = 40)
    private String property;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(nullable = false, length = 10)
    private String color;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private boolean done;

    /** The added column this is a value of; null for a built-in column, which {@code property} then names. */
    @Column(name = "column_id")
    private UUID columnId;

    protected TaskOption() {}

    TaskOption(UUID id, String property, String name, String color, int position) {
        this.id = id;
        this.property = property;
        this.name = name;
        this.color = color;
        this.position = position;
        if (property.length() == 36) {
            this.columnId = UUID.fromString(property);
        }
    }

    void rename(String name) { this.name = name; }
    void recolor(String color) { this.color = color; }
    void markDone(boolean done) { this.done = done; }
    void moveTo(int position) { this.position = position; }

    UUID getId() { return id; }
    String getProperty() { return property; }
    String getName() { return name; }
    String getColor() { return color; }
    int getPosition() { return position; }
    boolean isDone() { return done; }
}
