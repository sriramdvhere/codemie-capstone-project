package com.sriram.my.todo.app.service;

import com.sriram.my.todo.app.model.BulkOperationResult;
import com.sriram.my.todo.app.model.Priority;
import com.sriram.my.todo.app.model.Todo;
import com.sriram.my.todo.app.repository.TodoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TodoServiceTest {

    @Mock
    TodoRepository todoRepository;

    @InjectMocks
    TodoService todoService;

    @Test
    void getAllTodos_delegatesToRepository() {
        List<Todo> expected = List.of(new Todo(), new Todo());
        when(todoRepository.findAll()).thenReturn(expected);

        List<Todo> actual = todoService.getAllTodos();

        assertThat(actual).isSameAs(expected);
        verify(todoRepository).findAll();
        verifyNoMoreInteractions(todoRepository);
    }

    @Test
    void saveTodo_delegatesToRepository() {
        Todo input = new Todo();
        Todo saved = new Todo();
        saved.setId(10L);
        when(todoRepository.save(input)).thenReturn(saved);

        Todo actual = todoService.saveTodo(input);

        assertThat(actual).isSameAs(saved);
        verify(todoRepository).save(input);
        verifyNoMoreInteractions(todoRepository);
    }

    @Test
    void deleteTodo_delegatesToRepository() {
        todoService.deleteTodo(99L);

        verify(todoRepository).deleteById(99L);
        verifyNoMoreInteractions(todoRepository);
    }

    @Test
    void updateTodo_whenFound_marksCompletedAndSaves() {
        Todo existing = new Todo();
        existing.setId(1L);
        existing.setCompleted(false);

        when(todoRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(todoRepository.save(existing)).thenAnswer(inv -> inv.getArgument(0));

        Todo updated = todoService.updateTodo(1L);

        assertThat(updated.isCompleted()).isTrue();
        verify(todoRepository).findById(1L);
        verify(todoRepository).save(existing);
        verifyNoMoreInteractions(todoRepository);
    }

    @Test
    void updateTodo_whenMissing_throws() {
        when(todoRepository.findById(123L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> todoService.updateTodo(123L))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Todo not found with id 123");

        verify(todoRepository).findById(123L);
        verifyNoMoreInteractions(todoRepository);
    }

    @Test
    void searchTodos_buildsSpecificationAndDelegatesToRepository() {
        Sort sort = Sort.by(Sort.Direction.ASC, "dueDate");
        OffsetDateTime dueBefore = OffsetDateTime.parse("2030-01-01T00:00:00Z");

        List<Todo> expected = List.of(new Todo());
        when(todoRepository.findAll(any(Specification.class), eq(sort))).thenReturn(expected);

        List<Todo> actual = todoService.searchTodos(true, Priority.HIGH, dueBefore, sort);

        assertThat(actual).isSameAs(expected);
        verify(todoRepository).findAll(any(Specification.class), eq(sort));
        verifyNoMoreInteractions(todoRepository);
    }

    @Test
    void bulkComplete_whenNullOrEmpty_returnsEmptyResultAndDoesNotHitRepository() {
        BulkOperationResult r1 = todoService.bulkComplete(null);
        BulkOperationResult r2 = todoService.bulkComplete(List.of());

        assertThat(r1.getRequestedIds()).isEmpty();
        assertThat(r1.getProcessedIds()).isEmpty();
        assertThat(r1.getNotFoundIds()).isEmpty();

        assertThat(r2.getRequestedIds()).isEmpty();
        assertThat(r2.getProcessedIds()).isEmpty();
        assertThat(r2.getNotFoundIds()).isEmpty();

        verifyNoInteractions(todoRepository);
    }

    @Test
    void bulkComplete_marksFoundAsCompleted_savesAll_andReturnsFoundAndNotFound() {
        Todo t1 = new Todo();
        t1.setId(1L);
        t1.setCompleted(false);
        Todo t2 = new Todo();
        t2.setId(2L);
        t2.setCompleted(false);

        when(todoRepository.findAllById(List.of(1L, 2L, 999L))).thenReturn(List.of(t1, t2));

        BulkOperationResult result = todoService.bulkComplete(List.of(1L, 2L, 999L));

        assertThat(t1.isCompleted()).isTrue();
        assertThat(t2.isCompleted()).isTrue();

        assertThat(result.getRequestedIds()).containsExactly(1L, 2L, 999L);
        assertThat(result.getProcessedIds()).containsExactlyInAnyOrder(1L, 2L);
        assertThat(result.getNotFoundIds()).containsExactly(999L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Todo>> captor = ArgumentCaptor.forClass(List.class);
        verify(todoRepository).findAllById(List.of(1L, 2L, 999L));
        verify(todoRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).containsExactlyInAnyOrder(t1, t2);
        verifyNoMoreInteractions(todoRepository);
    }

    @Test
    void bulkDelete_whenNullOrEmpty_returnsEmptyResultAndDoesNotHitRepository() {
        BulkOperationResult r1 = todoService.bulkDelete(null);
        BulkOperationResult r2 = todoService.bulkDelete(List.of());

        assertThat(r1.getRequestedIds()).isEmpty();
        assertThat(r1.getProcessedIds()).isEmpty();
        assertThat(r1.getNotFoundIds()).isEmpty();

        assertThat(r2.getRequestedIds()).isEmpty();
        assertThat(r2.getProcessedIds()).isEmpty();
        assertThat(r2.getNotFoundIds()).isEmpty();

        verifyNoInteractions(todoRepository);
    }

    @Test
    void bulkDelete_deletesFound_andReturnsFoundAndNotFound() {
        Todo t1 = new Todo();
        t1.setId(1L);
        Todo t2 = new Todo();
        t2.setId(2L);

        when(todoRepository.findAllById(List.of(1L, 2L, 999L))).thenReturn(List.of(t1, t2));

        BulkOperationResult result = todoService.bulkDelete(List.of(1L, 2L, 999L));

        assertThat(result.getRequestedIds()).containsExactly(1L, 2L, 999L);
        assertThat(result.getProcessedIds()).containsExactlyInAnyOrder(1L, 2L);
        assertThat(result.getNotFoundIds()).containsExactly(999L);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Todo>> captor = ArgumentCaptor.forClass(List.class);
        verify(todoRepository).findAllById(List.of(1L, 2L, 999L));
        verify(todoRepository).deleteAll(captor.capture());
        assertThat(captor.getValue()).containsExactlyInAnyOrder(t1, t2);
        verifyNoMoreInteractions(todoRepository);
    }
}
