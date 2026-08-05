package com.sriram.my.todo.app.controller;

import com.sriram.my.todo.app.dto.BulkIdsRequest;
import com.sriram.my.todo.app.dto.BulkOperationResult;
import com.sriram.my.todo.app.dto.TodoPatchRequest;
import com.sriram.my.todo.app.dto.TodoStats;
import com.sriram.my.todo.app.model.Todo;
import com.sriram.my.todo.app.service.TodoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/todos")
@Tag(name = "Todo API", description = "CRUD and utility operations for Todo items")
public class TodoController {

    @Autowired
    private TodoService todoService;

    // -------------------------------------------------------------------------
    // KAN-86: GET all todos with optional filter and sort
    // -------------------------------------------------------------------------

    /**
     * Returns all todos.
     * Supports optional filtering by completed status and sorting.
     *
     * Examples:
     *   GET /api/todos
     *   GET /api/todos?completed=false
     *   GET /api/todos?sort=dueDate,asc
     *   GET /api/todos?completed=false&sort=priority,asc
     */
    @GetMapping
    @Operation(
        summary = "Get all todos",
        description = "Returns all todos. Optionally filter by completed status and sort by any field."
    )
    public List<Todo> getAllTodos(
            @Parameter(description = "Filter by completion status (true/false). Omit for all todos.")
            @RequestParam(required = false) Boolean completed,

            @Parameter(description = "Sort field and direction, e.g. 'dueDate,asc' or 'priority,desc'.")
            @RequestParam(required = false) String sort) {

        Sort sortSpec = Sort.unsorted();
        if (sort != null && !sort.isBlank()) {
            String[] parts = sort.split(",");
            String field = parts[0].trim();
            Sort.Direction direction = (parts.length > 1 && parts[1].trim().equalsIgnoreCase("desc"))
                    ? Sort.Direction.DESC : Sort.Direction.ASC;
            sortSpec = Sort.by(direction, field);
        }

        return todoService.getAllTodos(completed, sortSpec);
    }

    // -------------------------------------------------------------------------
    // Existing endpoints (preserved; backward-compatible)
    // -------------------------------------------------------------------------

    @PostMapping
    @Operation(summary = "Create a new todo")
    public Todo createTodo(@RequestBody Todo todo) {
        return todoService.saveTodo(todo);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a todo by ID")
    public void deleteTodo(
            @Parameter(description = "ID of the todo to delete") @PathVariable Long id) {
        todoService.deleteTodo(id);
    }

    @PutMapping("/{id}/completed")
    @Operation(summary = "Mark a todo as completed")
    public void updateTodo(
            @Parameter(description = "ID of the todo to mark as completed") @PathVariable Long id) {
        todoService.updateTodo(id);
    }

    // -------------------------------------------------------------------------
    // KAN-87: PATCH - partial update
    // -------------------------------------------------------------------------

    @PatchMapping("/{id}")
    @Operation(
        summary = "Partially update a todo",
        description = "Updates only the provided fields. An empty {} body is a valid no-op."
    )
    public ResponseEntity<Todo> patchTodo(
            @Parameter(description = "ID of the todo to update") @PathVariable Long id,
            @RequestBody TodoPatchRequest patch) {
        Todo updated = todoService.patchTodo(id, patch);
        return ResponseEntity.ok(updated);
    }

    // -------------------------------------------------------------------------
    // KAN-88: Bulk operations
    // -------------------------------------------------------------------------

    @PostMapping("/bulk/complete")
    @Operation(
        summary = "Bulk mark todos as completed",
        description = "Marks a list of todos as completed. Returns count of processed items and IDs not found."
    )
    public ResponseEntity<BulkOperationResult> bulkComplete(@RequestBody BulkIdsRequest request) {
        BulkOperationResult result = todoService.bulkComplete(request);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/bulk/delete")
    @Operation(
        summary = "Bulk delete todos",
        description = "Deletes a list of todos by ID. Returns count of deleted items and IDs not found."
    )
    public ResponseEntity<BulkOperationResult> bulkDelete(@RequestBody BulkIdsRequest request) {
        BulkOperationResult result = todoService.bulkDelete(request);
        return ResponseEntity.ok(result);
    }

    // -------------------------------------------------------------------------
    // KAN-89: Stats endpoint
    // -------------------------------------------------------------------------

    @GetMapping("/stats")
    @Operation(
        summary = "Get todo statistics",
        description = "Returns aggregated stats: total, completed, open, overdue, and due-soon (within 7 days by default)."
    )
    public ResponseEntity<TodoStats> getStats() {
        return ResponseEntity.ok(todoService.getStats());
    }
}
