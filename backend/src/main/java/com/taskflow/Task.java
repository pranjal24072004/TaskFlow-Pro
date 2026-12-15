package com.taskflow;
import jakarta.persistence.*;
import java.time.LocalDate;
@Entity @Table(name="tasks") public class Task {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false) public String title;
 @Column(length=2000) public String description="";
 @Enumerated(EnumType.STRING) @Column(nullable=false) public Status status=Status.TODO;
 public LocalDate dueDate;
 @ManyToOne(optional=false) public User owner;
 public enum Status { TODO, IN_PROGRESS, DONE }
}
