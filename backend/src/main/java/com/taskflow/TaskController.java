package com.taskflow;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.*;
@RestController @RequestMapping("/api/tasks") public class TaskController {
 private final TaskRepo tasks;private final UserRepo users;
 public TaskController(TaskRepo tasks,UserRepo users){this.tasks=tasks;this.users=users;}
 public record TaskInput(@NotBlank @Size(max=255) String title,@Size(max=2000) String description,Task.Status status,LocalDate dueDate){}
 public record TaskView(Long id,String title,String description,Task.Status status,LocalDate dueDate){}
 private User current(Authentication auth){return users.findByEmail(auth.getName()).orElseThrow();}
 private TaskView view(Task t){return new TaskView(t.id,t.title,t.description,t.status,t.dueDate);}
 @GetMapping public List<TaskView> list(Authentication auth){return tasks.findByOwnerIdOrderByIdDesc(current(auth).id).stream().map(this::view).toList();}
 @PostMapping public ResponseEntity<TaskView> create(@Valid @RequestBody TaskInput input,Authentication auth){Task t=new Task();t.owner=current(auth);apply(t,input);return ResponseEntity.status(201).body(view(tasks.save(t)));}
 @PutMapping("/{id}") public ResponseEntity<?> update(@PathVariable Long id,@Valid @RequestBody TaskInput input,Authentication auth){
  return tasks.findByIdAndOwnerId(id,current(auth).id).<ResponseEntity<?>>map(t->{apply(t,input);return ResponseEntity.ok(view(tasks.save(t)));}).orElseGet(()->ResponseEntity.notFound().build());
 }
 @DeleteMapping("/{id}") public ResponseEntity<Void> delete(@PathVariable Long id,Authentication auth){
  var t=tasks.findByIdAndOwnerId(id,current(auth).id);if(t.isEmpty())return ResponseEntity.notFound().build();tasks.delete(t.get());return ResponseEntity.noContent().build();
 }
 private void apply(Task t,TaskInput input){t.title=input.title().trim();t.description=input.description()==null?"":input.description();t.status=input.status()==null?Task.Status.TODO:input.status();t.dueDate=input.dueDate();}
}
