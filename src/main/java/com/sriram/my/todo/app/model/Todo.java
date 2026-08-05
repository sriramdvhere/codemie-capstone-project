package com.sriram.my.todo.app.model;

import jakarta.persistence.*;
import java.time.LocalDate;

/**
 * Represents a Todo item.
 *
 * Fields:
 *  - id: auto-generated primary key
 *  - title: the task description
 *  - completed: whether the task is done (default false)
 *  - dueDate: optional due date (nullable); used for filtering and stats
 *  - priority: optional priority level LOW/MEDIUM/HIGH (nullable);
 *              stored as ordinal — see {@link Priority} for ordering contract
 */
@Entity
public class Todo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;

    private Boolean completed = false;

    private LocalDate dueDate;

    @Enumerated(EnumType.ORDINAL)
    private Priority priority;

    // Getters and setters

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public Boolean getCompleted() {
        return completed;
    }

    public void setCompleted(Boolean completed) {
        this.completed = completed;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public Priority getPriority() {
        return priority;
    }

    public void setPriority(Priority priority) {
        this.priority = priority;
    }
}
