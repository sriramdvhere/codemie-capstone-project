package com.sriram.my.todo.app.dto;

/**
 * KAN-89: Statistics summary for all Todo items.
 * - totalTodos: total number of todos
 * - completedTodos: number of completed todos
 * - openTodos: number of incomplete todos
 * - overdueTodos: incomplete todos with dueDate before today
 * - dueSoonTodos: incomplete todos with dueDate within the next N days (default 7)
 */
public class TodoStats {

    private long totalTodos;
    private long completedTodos;
    private long openTodos;
    private long overdueTodos;
    private long dueSoonTodos;

    public TodoStats(long totalTodos, long completedTodos, long openTodos,
                     long overdueTodos, long dueSoonTodos) {
        this.totalTodos = totalTodos;
        this.completedTodos = completedTodos;
        this.openTodos = openTodos;
        this.overdueTodos = overdueTodos;
        this.dueSoonTodos = dueSoonTodos;
    }

    public long getTotalTodos() {
        return totalTodos;
    }

    public void setTotalTodos(long totalTodos) {
        this.totalTodos = totalTodos;
    }

    public long getCompletedTodos() {
        return completedTodos;
    }

    public void setCompletedTodos(long completedTodos) {
        this.completedTodos = completedTodos;
    }

    public long getOpenTodos() {
        return openTodos;
    }

    public void setOpenTodos(long openTodos) {
        this.openTodos = openTodos;
    }

    public long getOverdueTodos() {
        return overdueTodos;
    }

    public void setOverdueTodos(long overdueTodos) {
        this.overdueTodos = overdueTodos;
    }

    public long getDueSoonTodos() {
        return dueSoonTodos;
    }

    public void setDueSoonTodos(long dueSoonTodos) {
        this.dueSoonTodos = dueSoonTodos;
    }
}
