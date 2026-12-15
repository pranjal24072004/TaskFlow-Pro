package com.taskflow;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {
    private final TaskRepo tasks;
    private final CurrentUser currentUser;

    public TaskController(TaskRepo tasks, CurrentUser currentUser) {
        this.tasks = tasks;
        this.currentUser = currentUser;
    }

    public record TaskInput(@NotBlank @Size(max = 255) String title,
                            @Size(max = 2000) String description,
                            Task.Status status, LocalDate dueDate, Task.Priority priority) {}
    public record TaskView(Long id, String title, String description, Task.Status status,
                           LocalDate dueDate, Task.Priority priority, Long ownerId,
                           String ownerName, Long projectId) {}

    static TaskView view(Task t) {
        return new TaskView(t.id, t.title, t.description, t.status, t.dueDate,
                t.effectivePriority(), t.owner.id, t.owner.fullName,
                t.project == null ? null : t.project.id);
    }

    static void apply(Task t, TaskInput input) {
        t.title = input.title().trim();
        t.description = input.description() == null ? "" : input.description();
        t.status = input.status() == null ? Task.Status.TODO : input.status();
        t.dueDate = input.dueDate();
        t.priority = input.priority() == null ? t.effectivePriority() : input.priority();
    }

    @GetMapping
    public List<TaskView> list(Authentication auth) {
        return tasks.findByOwnerIdAndProjectIsNullOrderByIdDesc(currentUser.get(auth).id)
                .stream().map(TaskController::view).toList();
    }

    @PostMapping
    public ResponseEntity<TaskView> create(@Valid @RequestBody TaskInput input, Authentication auth) {
        Task t = new Task();
        t.owner = currentUser.get(auth);
        apply(t, input);
        return ResponseEntity.status(201).body(view(tasks.save(t)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @Valid @RequestBody TaskInput input, Authentication auth) {
        return tasks.findByIdAndOwnerIdAndProjectIsNull(id, currentUser.get(auth).id)
                .<ResponseEntity<?>>map(t -> { apply(t, input); return ResponseEntity.ok(view(tasks.save(t))); })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, Authentication auth) {
        var task = tasks.findByIdAndOwnerIdAndProjectIsNull(id, currentUser.get(auth).id);
        if (task.isEmpty()) return ResponseEntity.notFound().build();
        tasks.delete(task.get());
        return ResponseEntity.noContent().build();
    }
}
