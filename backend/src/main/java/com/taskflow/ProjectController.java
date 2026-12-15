package com.taskflow;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/projects")
@Transactional
public class ProjectController {
    private final ProjectRepo projects;
    private final TaskRepo tasks;
    private final UserRepo users;
    private final CurrentUser current;

    public ProjectController(ProjectRepo projects, TaskRepo tasks, UserRepo users, CurrentUser current) {
        this.projects = projects;
        this.tasks = tasks;
        this.users = users;
        this.current = current;
    }

    public record ProjectInput(@NotBlank @Size(max = 120) String name, @Size(max = 1000) String description) {}
    public record MemberInput(@NotBlank @Email @Size(max = 255) String email) {}
    public record ProjectTaskInput(@NotBlank @Size(max = 255) String title, @Size(max = 2000) String description,
                                   Task.Status status, LocalDate dueDate, Task.Priority priority, @NotNull Long ownerId) {}
    public record StatusInput(@NotNull Task.Status status) {}
    public record ProjectView(Long id, String name, String description, String managerName, Long managerId, boolean canManage,
                              int memberCount) {}
    public record ProjectDetails(ProjectView project, List<UserView> members, List<TaskController.TaskView> tasks) {}

    private boolean member(Project project, User user) {
        return project.members.stream().anyMatch(m -> m.id.equals(user.id));
    }

    private boolean canManage(Project project, User user) {
        return user.role == User.Role.ADMIN ||
                (user.role == User.Role.MANAGER && project.manager.id.equals(user.id));
    }

    private Project accessible(Long id, User user) {
        Project p = projects.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!canManage(p, user) && !member(p, user))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found");
        return p;
    }

    private void requireManage(Project p, User user) {
        if (!canManage(p, user)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Project manager access required");
    }

    private ProjectView view(Project p, User user) {
        return new ProjectView(p.id, p.name, p.description, p.manager.fullName, p.manager.id,
                canManage(p, user), p.members.size());
    }

    private Task task(Long projectId, Long taskId) {
        return tasks.findByIdAndProjectId(taskId, projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found"));
    }

    private void applyTask(Project p, Task t, ProjectTaskInput input) {
        User assignee = p.members.stream().filter(m -> m.id.equals(input.ownerId())).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Assignee must be a project member"));
        TaskController.apply(t, new TaskController.TaskInput(input.title(), input.description(),
                input.status(), input.dueDate(), input.priority()));
        t.owner = assignee;
        t.project = p;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<ProjectView> list(Authentication auth) {
        User user = current.get(auth);
        var accessible = user.role == User.Role.ADMIN ? projects.findAll() : projects.findForMember(user.id);
        return accessible.stream().sorted(Comparator.comparing((Project p) -> p.id).reversed())
                .map(p -> view(p, user)).toList();
    }

    @PostMapping
    public ResponseEntity<ProjectView> create(@Valid @RequestBody ProjectInput input, Authentication auth) {
        User user = current.get(auth);
        if (!CurrentUser.isLeader(user))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only managers and administrators can create projects");
        Project p = new Project();
        p.name = input.name().trim();
        p.description = input.description() == null ? "" : input.description().trim();
        p.manager = user;
        p.members.add(user);
        return ResponseEntity.status(201).body(view(projects.save(p), user));
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public ProjectDetails details(@PathVariable Long id, Authentication auth) {
        User user = current.get(auth);
        Project p = accessible(id, user);
        // Members see only their own assigned work; managers see all team work.
        var visibleTasks = tasks.findByProjectIdOrderByIdDesc(id).stream()
                .filter(t -> canManage(p, user) || t.owner.id.equals(user.id))
                .map(TaskController::view).toList();
        List<UserView> members = canManage(p, user)
                ? p.members.stream().sorted(Comparator.comparing(u -> u.fullName)).map(UserView::from).toList()
                : List.of(UserView.from(user));
        return new ProjectDetails(view(p, user), members, visibleTasks);
    }

    @PostMapping("/{id}/members")
    public ResponseEntity<UserView> addMember(@PathVariable Long id, @Valid @RequestBody MemberInput input, Authentication auth) {
        User user = current.get(auth);
        Project project = accessible(id, user);
        requireManage(project, user);
        User newMember = users.findByEmail(input.email().trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No registered user has that email"));
        if (!member(project, newMember)) {
            project.members.add(newMember);
            projects.save(project);
        }
        return ResponseEntity.ok(UserView.from(newMember));
    }

    @DeleteMapping("/{id}/members/{memberId}")
    public ResponseEntity<Void> removeMember(@PathVariable Long id, @PathVariable Long memberId, Authentication auth) {
        User user = current.get(auth);
        Project project = accessible(id, user);
        requireManage(project, user);
        if (project.manager.id.equals(memberId))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The project owner cannot be removed");
        if (tasks.existsByProjectIdAndOwnerId(id, memberId))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Reassign or delete this member's tasks first");
        project.members.removeIf(m -> m.id.equals(memberId));
        projects.save(project);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/tasks")
    public ResponseEntity<TaskController.TaskView> createTask(@PathVariable Long id,
            @Valid @RequestBody ProjectTaskInput input, Authentication auth) {
        User user = current.get(auth);
        Project project = accessible(id, user);
        requireManage(project, user);
        Task t = new Task();
        applyTask(project, t, input);
        return ResponseEntity.status(201).body(TaskController.view(tasks.save(t)));
    }

    @PutMapping("/{id}/tasks/{taskId}")
    public TaskController.TaskView updateTask(@PathVariable Long id, @PathVariable Long taskId,
            @Valid @RequestBody ProjectTaskInput input, Authentication auth) {
        User user = current.get(auth);
        Project p = accessible(id, user);
        requireManage(p, user);
        Task t = task(id, taskId);
        applyTask(p, t, input);
        return TaskController.view(tasks.save(t));
    }

    @PutMapping("/{id}/tasks/{taskId}/status")
    public TaskController.TaskView updateStatus(@PathVariable Long id, @PathVariable Long taskId,
            @Valid @RequestBody StatusInput input, Authentication auth) {
        User user = current.get(auth);
        Project p = accessible(id, user);
        Task t = task(id, taskId);
        if (!canManage(p, user) && !t.owner.id.equals(user.id))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found");
        t.status = input.status();
        return TaskController.view(tasks.save(t));
    }

    @DeleteMapping("/{id}/tasks/{taskId}")
    public ResponseEntity<Void> deleteTask(@PathVariable Long id, @PathVariable Long taskId, Authentication auth) {
        User user = current.get(auth);
        Project p = accessible(id, user);
        requireManage(p, user);
        tasks.delete(task(id, taskId));
        return ResponseEntity.noContent().build();
    }
}
