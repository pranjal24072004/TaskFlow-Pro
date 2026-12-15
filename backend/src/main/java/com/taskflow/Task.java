package com.taskflow;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "tasks")
public class Task {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(nullable = false)
    public String title;
    @Column(length = 2000)
    public String description = "";
    @Enumerated(EnumType.STRING) @Column(nullable = false)
    public Status status = Status.TODO;
    @Enumerated(EnumType.STRING)
    public Priority priority = Priority.MEDIUM;
    public LocalDate dueDate;
    @ManyToOne(optional = false)
    public User owner;
    // Nullable to keep existing personal tasks private and compatible with v1.
    @ManyToOne
    public Project project;

    public enum Status { TODO, IN_PROGRESS, DONE }
    public enum Priority { LOW, MEDIUM, HIGH, URGENT }

    public Priority effectivePriority() {
        return priority == null ? Priority.MEDIUM : priority;
    }
}
