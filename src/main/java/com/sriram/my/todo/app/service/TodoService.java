package com.sriram.my.todo.app.service;

import com.sriram.my.todo.app.model.*;
import com.sriram.my.todo.app.repository.TodoRepository;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class TodoService {
    private final TodoRepository todoRepository;

    public TodoService(TodoRepository todoRepository) {
        this.todoRepository = todoRepository;
    }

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
                .orElseThrow(() -> new RuntimeException("Todo not found with id " + id));
        todo.setCompleted(true);
        return todoRepository.save(todo);
    }

    /**
     * Flexible todo search: by completed, priority, dueBefore, sort field
     */
    public List<Todo> searchTodos(Boolean completed, Priority priority, OffsetDateTime dueBefore, Sort sort) {
        Specification<Todo> spec = Specification.where(null);

        if (completed != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("completed"), completed));
        }
        if (priority != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("priority"), priority));
        }
        if (dueBefore != null) {
            spec = spec.and((root, query, cb) -> cb.lessThan(root.get("dueDate"), dueBefore));
        }
        return todoRepository.findAll(spec, sort);
    }

    /**
     * Bulk mark todos as completed
     */
    @Transactional
    public BulkOperationResult bulkComplete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return new BulkOperationResult(Collections.emptyList(), Collections.emptyList(), Collections.emptyList());
        }
        List<Todo> found = todoRepository.findAllById(ids);
        Set<Long> foundIds = found.stream().map(Todo::getId).collect(Collectors.toSet());
        List<Long> notFoundIds = ids.stream().filter(id -> !foundIds.contains(id)).collect(Collectors.toList());

        for (Todo todo : found) {
            todo.setCompleted(true);
        }
        todoRepository.saveAll(found);

        return new BulkOperationResult(ids, new ArrayList<>(foundIds), notFoundIds);
    }

    /**
     * Bulk delete todos
     */
    @Transactional
    public BulkOperationResult bulkDelete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return new BulkOperationResult(Collections.emptyList(), Collections.emptyList(), Collections.emptyList());
        }
        List<Todo> found = todoRepository.findAllById(ids);
        Set<Long> foundIds = found.stream().map(Todo::getId).collect(Collectors.toSet());
        List<Long> notFoundIds = ids.stream().filter(id -> !foundIds.contains(id)).collect(Collectors.toList());

        todoRepository.deleteAll(found);

        return new BulkOperationResult(ids, new ArrayList<>(foundIds), notFoundIds);
    }
}
