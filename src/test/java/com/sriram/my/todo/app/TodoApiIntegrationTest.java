package com.sriram.my.todo.app;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sriram.my.ToDoApplication;
import com.sriram.my.todo.app.model.BulkOperationRequest;
import com.sriram.my.todo.app.model.Priority;
import com.sriram.my.todo.app.model.Todo;
import com.sriram.my.todo.app.repository.TodoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = ToDoApplication.class)
@AutoConfigureMockMvc
class TodoApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TodoRepository todoRepository;

    @BeforeEach
    void setUp() {
        todoRepository.deleteAll();
    }

    // ===== CRUD TESTS =====

    @Test
    void shouldCreateTodoWithMinimalFields() throws Exception {
        Todo todo = new Todo(null, "Buy groceries", false, null, null, null);

        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(todo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Buy groceries"))
                .andExpect(jsonPath("$.completed").value(false));
    }

    @Test
    void shouldCreateTodoWithAllFields() throws Exception {
        OffsetDateTime dueDate = OffsetDateTime.of(2026, 12, 31, 23, 59, 0, 0, ZoneOffset.UTC);
        Todo todo = new Todo(null, "Complete project", false, dueDate, Priority.HIGH,
                new HashSet<>(Arrays.asList("work", "urgent")));

        MvcResult result = mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(todo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Complete project"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.tags").isArray())
                .andReturn();

        Todo created = objectMapper.readValue(result.getResponse().getContentAsString(), Todo.class);
        assertNotNull(created.getId());
        assertTrue(created.getTags().contains("work"));
        assertTrue(created.getTags().contains("urgent"));
        assertEquals(Priority.HIGH, created.getPriority());
        assertNotNull(created.getDueDate());
    }

    @Test
    void shouldListAllTodos() throws Exception {
        todoRepository.save(new Todo(null, "Task 1", false, null, null, null));
        todoRepository.save(new Todo(null, "Task 2", true, null, Priority.LOW, null));

        mockMvc.perform(get("/api/todos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("Task 1", "Task 2")));
    }

    @Test
    void shouldReturnEmptyListWhenNoTodos() throws Exception {
        mockMvc.perform(get("/api/todos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void shouldMarkTodoAsCompleted() throws Exception {
        Todo saved = todoRepository.save(new Todo(null, "Do laundry", false, null, null, null));

        mockMvc.perform(put("/api/todos/{id}/completed", saved.getId()))
                .andExpect(status().isOk());

        Todo updated = todoRepository.findById(saved.getId()).orElseThrow();
        assertTrue(updated.isCompleted());
    }

    @Test
    void shouldDeleteTodo() throws Exception {
        Todo saved = todoRepository.save(new Todo(null, "Delete me", false, null, null, null));
        Long id = saved.getId();

        mockMvc.perform(delete("/api/todos/{id}", id))
                .andExpect(status().isOk());

        assertFalse(todoRepository.existsById(id));
    }

    @Test
    void shouldPersistTagsPriorityAndDueDate() throws Exception {
        OffsetDateTime dueDate = OffsetDateTime.of(2026, 9, 1, 9, 0, 0, 0, ZoneOffset.UTC);
        Todo todo = new Todo(null, "Tagged task", false, dueDate, Priority.MEDIUM,
                new HashSet<>(Arrays.asList("home", "personal")));

        MvcResult result = mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(todo)))
                .andExpect(status().isOk())
                .andReturn();

        Todo created = objectMapper.readValue(result.getResponse().getContentAsString(), Todo.class);
        Todo fromDb = todoRepository.findById(created.getId()).orElseThrow();
        assertEquals(Priority.MEDIUM, fromDb.getPriority());
        assertNotNull(fromDb.getDueDate());
        assertTrue(fromDb.getTags().containsAll(Arrays.asList("home", "personal")));
    }

    // ===== SEARCH ENDPOINT TESTS (KAN-97) =====

    @Test
    void shouldSearchReturnsAllTodosWithNoParams() throws Exception {
        todoRepository.save(new Todo(null, "Task A", false, null, null, null));
        todoRepository.save(new Todo(null, "Task B", true, null, null, null));

        mockMvc.perform(get("/api/todos/search"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void shouldFilterByCompleted() throws Exception {
        todoRepository.save(new Todo(null, "Done task", true, null, null, null));
        todoRepository.save(new Todo(null, "Pending task", false, null, null, null));

        mockMvc.perform(get("/api/todos/search").param("completed", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Done task"));

        mockMvc.perform(get("/api/todos/search").param("completed", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Pending task"));
    }

    @Test
    void shouldFilterByPriority() throws Exception {
        todoRepository.save(new Todo(null, "High prio", false, null, Priority.HIGH, null));
        todoRepository.save(new Todo(null, "Low prio", false, null, Priority.LOW, null));
        todoRepository.save(new Todo(null, "No prio", false, null, null, null));

        mockMvc.perform(get("/api/todos/search").param("priority", "HIGH"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("High prio"));

        mockMvc.perform(get("/api/todos/search").param("priority", "LOW"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Low prio"));
    }

    @Test
    void shouldFilterByDueBefore() throws Exception {
        OffsetDateTime past = OffsetDateTime.of(2025, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC);
        OffsetDateTime future = OffsetDateTime.of(2027, 12, 31, 0, 0, 0, 0, ZoneOffset.UTC);

        todoRepository.save(new Todo(null, "Past task", false, past, null, null));
        todoRepository.save(new Todo(null, "Future task", false, future, null, null));
        todoRepository.save(new Todo(null, "No due date", false, null, null, null));

        mockMvc.perform(get("/api/todos/search").param("dueBefore", "2026-01-01T00:00:00Z"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Past task"));
    }

    @Test
    void shouldCombineMultipleSearchFilters() throws Exception {
        OffsetDateTime past = OffsetDateTime.of(2025, 6, 15, 0, 0, 0, 0, ZoneOffset.UTC);
        OffsetDateTime future = OffsetDateTime.of(2027, 6, 15, 0, 0, 0, 0, ZoneOffset.UTC);

        todoRepository.save(new Todo(null, "Match", false, past, Priority.HIGH, null));
        todoRepository.save(new Todo(null, "Wrong priority", false, past, Priority.LOW, null));
        todoRepository.save(new Todo(null, "Wrong date", false, future, Priority.HIGH, null));
        todoRepository.save(new Todo(null, "Completed", true, past, Priority.HIGH, null));

        mockMvc.perform(get("/api/todos/search")
                        .param("completed", "false")
                        .param("priority", "HIGH")
                        .param("dueBefore", "2026-01-01T00:00:00Z"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Match"));
    }

    @Test
    void shouldSortByDueDateAscending() throws Exception {
        OffsetDateTime date1 = OffsetDateTime.of(2026, 3, 1, 0, 0, 0, 0, ZoneOffset.UTC);
        OffsetDateTime date2 = OffsetDateTime.of(2026, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC);
        OffsetDateTime date3 = OffsetDateTime.of(2026, 6, 1, 0, 0, 0, 0, ZoneOffset.UTC);

        todoRepository.save(new Todo(null, "March task", false, date1, null, null));
        todoRepository.save(new Todo(null, "January task", false, date2, null, null));
        todoRepository.save(new Todo(null, "June task", false, date3, null, null));

        mockMvc.perform(get("/api/todos/search").param("sort", "dueDate").param("dir", "asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("January task"))
                .andExpect(jsonPath("$[1].title").value("March task"))
                .andExpect(jsonPath("$[2].title").value("June task"));
    }

    @Test
    void shouldSortByDueDateDescending() throws Exception {
        OffsetDateTime date1 = OffsetDateTime.of(2026, 3, 1, 0, 0, 0, 0, ZoneOffset.UTC);
        OffsetDateTime date2 = OffsetDateTime.of(2026, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC);
        OffsetDateTime date3 = OffsetDateTime.of(2026, 6, 1, 0, 0, 0, 0, ZoneOffset.UTC);

        todoRepository.save(new Todo(null, "March task", false, date1, null, null));
        todoRepository.save(new Todo(null, "January task", false, date2, null, null));
        todoRepository.save(new Todo(null, "June task", false, date3, null, null));

        mockMvc.perform(get("/api/todos/search").param("sort", "dueDate").param("dir", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("June task"))
                .andExpect(jsonPath("$[1].title").value("March task"))
                .andExpect(jsonPath("$[2].title").value("January task"));
    }

    // ===== BULK COMPLETE TESTS (KAN-98) =====

    @Test
    void shouldBulkCompleteMultipleTodos() throws Exception {
        Todo t1 = todoRepository.save(new Todo(null, "Task 1", false, null, null, null));
        Todo t2 = todoRepository.save(new Todo(null, "Task 2", false, null, null, null));
        Todo t3 = todoRepository.save(new Todo(null, "Task 3", false, null, null, null));

        BulkOperationRequest request = new BulkOperationRequest(
                Arrays.asList(t1.getId(), t2.getId(), t3.getId()));

        mockMvc.perform(put("/api/todos/bulk/completed")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processedCount").value(3))
                .andExpect(jsonPath("$.requestedIds", hasSize(3)))
                .andExpect(jsonPath("$.processedIds", hasSize(3)))
                .andExpect(jsonPath("$.notFoundIds", hasSize(0)));

        assertTrue(todoRepository.findById(t1.getId()).orElseThrow().isCompleted());
        assertTrue(todoRepository.findById(t2.getId()).orElseThrow().isCompleted());
        assertTrue(todoRepository.findById(t3.getId()).orElseThrow().isCompleted());
    }

    @Test
    void shouldBulkCompletePartialSuccessWithNonExistentIds() throws Exception {
        Todo t1 = todoRepository.save(new Todo(null, "Existing task", false, null, null, null));
        Long nonExistentId = 99999L;

        BulkOperationRequest request = new BulkOperationRequest(
                Arrays.asList(t1.getId(), nonExistentId));

        mockMvc.perform(put("/api/todos/bulk/completed")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processedCount").value(1))
                .andExpect(jsonPath("$.processedIds", hasSize(1)))
                .andExpect(jsonPath("$.notFoundIds", hasSize(1)))
                .andExpect(jsonPath("$.notFoundIds[0]").value(nonExistentId));

        assertTrue(todoRepository.findById(t1.getId()).orElseThrow().isCompleted());
    }

    @Test
    void shouldReturnBadRequestForEmptyBulkCompleteIds() throws Exception {
        BulkOperationRequest request = new BulkOperationRequest(Collections.emptyList());

        mockMvc.perform(put("/api/todos/bulk/completed")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldBulkCompleteAllNonExistentIds() throws Exception {
        BulkOperationRequest request = new BulkOperationRequest(Arrays.asList(99998L, 99999L));

        mockMvc.perform(put("/api/todos/bulk/completed")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processedCount").value(0))
                .andExpect(jsonPath("$.notFoundIds", hasSize(2)));
    }

    // ===== BULK DELETE TESTS (KAN-98) =====

    @Test
    void shouldBulkDeleteMultipleTodos() throws Exception {
        Todo t1 = todoRepository.save(new Todo(null, "Delete 1", false, null, null, null));
        Todo t2 = todoRepository.save(new Todo(null, "Delete 2", false, null, null, null));
        Todo t3 = todoRepository.save(new Todo(null, "Keep me", false, null, null, null));

        BulkOperationRequest request = new BulkOperationRequest(
                Arrays.asList(t1.getId(), t2.getId()));

        mockMvc.perform(delete("/api/todos/bulk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processedCount").value(2))
                .andExpect(jsonPath("$.processedIds", hasSize(2)))
                .andExpect(jsonPath("$.notFoundIds", hasSize(0)));

        assertFalse(todoRepository.existsById(t1.getId()));
        assertFalse(todoRepository.existsById(t2.getId()));
        assertTrue(todoRepository.existsById(t3.getId()));
        assertEquals(1, todoRepository.count());
    }

    @Test
    void shouldBulkDeletePartialSuccessWithNonExistentIds() throws Exception {
        Todo t1 = todoRepository.save(new Todo(null, "Will be deleted", false, null, null, null));
        Long nonExistentId = 88888L;

        BulkOperationRequest request = new BulkOperationRequest(
                Arrays.asList(t1.getId(), nonExistentId));

        mockMvc.perform(delete("/api/todos/bulk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processedCount").value(1))
                .andExpect(jsonPath("$.notFoundIds[0]").value(nonExistentId));

        assertFalse(todoRepository.existsById(t1.getId()));
    }

    @Test
    void shouldReturnBadRequestForEmptyBulkDeleteIds() throws Exception {
        BulkOperationRequest request = new BulkOperationRequest(Collections.emptyList());

        mockMvc.perform(delete("/api/todos/bulk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    // ===== REGRESSION TESTS =====

    @Test
    void shouldGetAllTodosRemainsUnchangedAfterNewFieldsAdded() throws Exception {
        String legacyPayload = "{\"title\": \"Legacy todo\", \"completed\": false}";

        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(legacyPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Legacy todo"))
                .andExpect(jsonPath("$.completed").value(false));

        mockMvc.perform(get("/api/todos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Legacy todo"));
    }

    @Test
    void shouldKeepExistingSingleDeleteEndpointFunctional() throws Exception {
        Todo saved = todoRepository.save(new Todo(null, "Single delete test", false, null, null, null));

        mockMvc.perform(delete("/api/todos/{id}", saved.getId()))
                .andExpect(status().isOk());

        assertEquals(0, todoRepository.count());
    }

    @Test
    void shouldKeepExistingSingleCompleteEndpointFunctional() throws Exception {
        Todo saved = todoRepository.save(new Todo(null, "Single complete test", false, null, null, null));

        mockMvc.perform(put("/api/todos/{id}/completed", saved.getId()))
                .andExpect(status().isOk());

        assertTrue(todoRepository.findById(saved.getId()).orElseThrow().isCompleted());
    }

    @Test
    void shouldSupportTagsInCreateAndList() throws Exception {
        Todo todo = new Todo(null, "Tagged todo", false, null, null,
                new HashSet<>(Arrays.asList("work", "home")));

        mockMvc.perform(post("/api/todos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(todo)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags").isArray())
                .andExpect(jsonPath("$.tags", hasSize(2)));

        mockMvc.perform(get("/api/todos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tags", hasSize(2)));
    }
}