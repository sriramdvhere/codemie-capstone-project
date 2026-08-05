package com.sriram.my.todo.app.model;

/**
 * Priority levels for a Todo item.
 *
 * IMPORTANT: The ordinal order (LOW=0, MEDIUM=1, HIGH=2) is persisted
 * in the database via @Enumerated(EnumType.ORDINAL). Do NOT reorder or
 * insert values — doing so would corrupt existing data and break sort
 * ordering (which relies on ascending ordinal for LOW->HIGH).
 */
public enum Priority {
    LOW,
    MEDIUM,
    HIGH
}
