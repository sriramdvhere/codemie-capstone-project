package com.sriram.my.todo.app.repository;

import com.sriram.my.todo.app.model.Todo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface TodoRepository extends JpaRepository<Todo, Long>, JpaSpecificationExecutor<Todo> {
    // JpaSpecificationExecutor provides flexible/search queries
}
