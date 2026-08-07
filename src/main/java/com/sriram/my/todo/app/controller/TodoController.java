package com.sriram.my.todo.app.controller;

import com.sriram.my.todo.app.model.*;
import com.sriram.my.todo.app.service.TodoService;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/todos")
public class TodoController {
    private final TodoService todoService;

    public TodoController(TodoService todoService) {
        this.todoService = todoService;
    }

    @GetMapping
    public List<Todo> getAllTodos() {
        return todoService.getAllTodos();
    }

    @PostMapping
    public Todo createTodo(@RequestBody Todo todo) {
        return todoService.saveTodo(todo);
    }

    @DeleteMapping("/{id}")
    public void deleteTodo(@PathVariable Long id) {
        todoService.deleteTodo(id);
    }

    @PutMapping("/{id}/completed")
    public void updateTodo(@PathVariable Long id) {
        todoService.updateTodo(id);
    }

    // --- Flexible Search Endpoint ---
    @GetMapping("/search")
    public ResponseEntity<List<Todo>> searchTodos(
            @RequestParam(required = false) Boolean completed,
            @RequestParam(required = false) Priority priority,
            @RequestParam(required = false) OffsetDateTime dueBefore,
            @RequestParam(required = false, defaultValue = "id") String sort,
            @RequestParam(required = false, defaultValue = "asc") String dir
    ) {
        Sort.Direction direction = ("desc".equalsIgnoreCase(dir)) ? Sort.Direction.DESC : Sort.Direction.ASC;
        Sort sortObj = Sort.by(direction, sort);
        List<Todo> results = todoService.searchTodos(completed, priority, dueBefore, sortObj);
        return ResponseEntity.ok(results);
    }

    // Bulk complete endpoint
    @PutMapping("/bulk/completed")
    public ResponseEntity<BulkOperationResult> bulkComplete(@RequestBody BulkOperationRequest request) {
        if (request == null || request.getIds() == null || request.getIds().isEmpty()) {
            return ResponseEntity.badRequest().body(new BulkOperationResult());
        }
        BulkOperationResult result = todoService.bulkComplete(request.getIds());
        return ResponseEntity.ok(result);
    }

    // Bulk delete endpoint
    @DeleteMapping("/bulk")
    public ResponseEntity<BulkOperationResult> bulkDelete(@RequestBody BulkOperationRequest request) {
        if (request == null || request.getIds() == null || request.getIds().isEmpty()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new BulkOperationResult());
        }
        BulkOperationResult result = todoService.bulkDelete(request.getIds());
        return ResponseEntity.ok(result);
    }
}
