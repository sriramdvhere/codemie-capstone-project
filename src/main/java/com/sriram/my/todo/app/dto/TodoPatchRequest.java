package com.sriram.my.todo.app.dto;

import com.sriram.my.todo.app.model.Priority;
import java.time.LocalDate;

/**
 * KAN-87: DTO for partial update (PATCH) of a Todo.
 * All fields are nullable — only non-null fields will be applied.
 * An empty {} payload is a valid no-op.
 */
public class TodoPatchRequest {

    private String title;
    private Boolean completed;
    private LocalDate dueDate;
    private Priority priority;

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
