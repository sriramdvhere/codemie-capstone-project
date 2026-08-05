package com.sriram.my.todo.app.service;

import com.sriram.my.todo.app.dto.BulkIdsRequest;
import com.sriram.my.todo.app.dto.BulkOperationResult;
import com.sriram.my.todo.app.dto.TodoPatchRequest;
import com.sriram.my.todo.app.dto.TodoStats;
import com.sriram.my.todo.app.exception.ResourceNotFoundException;
import com.sriram.my.todo.app.model.Todo;
import com.sriram.my.todo.app.repository.TodoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class TodoService {

    @Autowired
    private TodoRepository todoRepository;

    /**
     * Number of days ahead used to define "due soon" in stats (KAN-89).
     * Configurable via application.properties: app.due-soon-window-days (default 7).
     */
    @Value("${app.due-soon-window-days:7}")
    private int dueSoonWindowDays;

    // -------------------------------------------------------------------------
    // KAN-86: Get all todos with optional completed filter and sorting
    // -------------------------------------------------------------------------

    /**
     * Returns all todos. Optionally filters by completed status and applies sorting.
     *
     * @param completed nullable filter; if null all todos are returned
     * @param sort      Spring Data Sort descriptor (e.g. Sort.by("dueDate").ascending())
     */
    public List<Todo> getAllTodos(Boolean completed, Sort sort) {
        if (completed != null) {
            return todoRepository.findByCompleted(completed, sort);
        }
        return todoRepository.findAll(sort);
    }

    // -------------------------------------------------------------------------
    // Existing operations (preserved; backward-compatible)
    // -------------------------------------------------------------------------

    public List<Todo> getAllTodos() {
        return todoRepository.findAll();
    }

    public Todo saveTodo(Todo todo) {
        return todoRepository.save(todo);
    }

    public void deleteTodo(Long id) {
        todoRepository.deleteById(id);
    }

    public Todo updateTodo(long id) {
        Todo todo = todoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Todo not found with id " + id));
        todo.setCompleted(true);
        return todoRepository.save(todo);
    }

    // -------------------------------------------------------------------------
    // KAN-87: Partial update (PATCH)
    // -------------------------------------------------------------------------

    /**
     * Applies a partial update to a Todo. Only non-null fields in the request
     * are applied. An empty patch ({}) is treated as a no-op and the unchanged
     * resource is returned.
     */
    public Todo patchTodo(Long id, TodoPatchRequest patch) {
        Todo todo = todoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Todo not found with id " + id));

        if (patch.getTitle() != null) {
            todo.setTitle(patch.getTitle());
        }
        if (patch.getCompleted() != null) {
            todo.setCompleted(patch.getCompleted());
        }
        if (patch.getDueDate() != null) {
            todo.setDueDate(patch.getDueDate());
        }
        if (patch.getPriority() != null) {
            todo.setPriority(patch.getPriority());
        }

        return todoRepository.save(todo);
    }

    // -------------------------------------------------------------------------
    // KAN-88: Bulk operations
    // -------------------------------------------------------------------------

    /**
     * Marks a list of todos as completed.
     * Deduplicates IDs, reports not-found IDs in the result.
     */
    public BulkOperationResult bulkComplete(BulkIdsRequest request) {
        List<Long> uniqueIds = request.getIds().stream().distinct().collect(Collectors.toList());
        List<Long> notFoundIds = new ArrayList<>();
        int processedCount = 0;

        for (Long id : uniqueIds) {
            todoRepository.findById(id).ifPresentOrElse(todo -> {
                todo.setCompleted(true);
                todoRepository.save(todo);
            }, () -> notFoundIds.add(id));
        }

        processedCount = uniqueIds.size() - notFoundIds.size();
        return new BulkOperationResult(processedCount, notFoundIds);
    }

    /**
     * Deletes a list of todos by ID.
     * Deduplicates IDs, reports not-found IDs in the result.
     */
    public BulkOperationResult bulkDelete(BulkIdsRequest request) {
        List<Long> uniqueIds = request.getIds().stream().distinct().collect(Collectors.toList());
        List<Long> notFoundIds = new ArrayList<>();

        for (Long id : uniqueIds) {
            if (todoRepository.existsById(id)) {
                todoRepository.deleteById(id);
            } else {
                notFoundIds.add(id);
            }
        }

        int processedCount = uniqueIds.size() - notFoundIds.size();
        return new BulkOperationResult(processedCount, notFoundIds);
    }

    // -------------------------------------------------------------------------
    // KAN-89: Stats endpoint
    // -------------------------------------------------------------------------

    /**
     * Computes aggregated statistics for all todos.
     * Uses dueSoonWindowDays (default 7, configurable) to define "due soon".
     */
    public TodoStats getStats() {
        long total = todoRepository.count();
        long completed = todoRepository.countByCompleted(true);
        long open = total - completed;
        LocalDate today = LocalDate.now();
        LocalDate windowEnd = today.plusDays(dueSoonWindowDays);
        long overdue = todoRepository.countOverdue(today);
        long dueSoon = todoRepository.countDueSoon(today, windowEnd);
        return new TodoStats(total, completed, open, overdue, dueSoon);
    }
}
