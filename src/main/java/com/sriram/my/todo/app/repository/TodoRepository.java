package com.sriram.my.todo.app.repository;

import com.sriram.my.todo.app.model.Todo;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface TodoRepository extends JpaRepository<Todo, Long> {

    // KAN-86: filter by completed status with sorting
    List<Todo> findByCompleted(Boolean completed, Sort sort);

    // KAN-89: count by completion status for stats
    long countByCompleted(Boolean completed);

    // KAN-89: count overdue todos (dueDate < today, not completed)
    @Query("SELECT COUNT(t) FROM Todo t WHERE t.completed = false AND t.dueDate IS NOT NULL AND t.dueDate < :today")
    long countOverdue(@Param("today") LocalDate today);

    // KAN-89: count due-soon todos (dueDate between today and today+windowDays, not completed)
    @Query("SELECT COUNT(t) FROM Todo t WHERE t.completed = false AND t.dueDate IS NOT NULL AND t.dueDate >= :today AND t.dueDate <= :windowEnd")
    long countDueSoon(@Param("today") LocalDate today, @Param("windowEnd") LocalDate windowEnd);
}
