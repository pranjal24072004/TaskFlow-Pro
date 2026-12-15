package com.taskflow;
import jakarta.persistence.*;
@Entity @Table(name="users") public class User {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false,unique=true) public String email;
 @Column(nullable=false) public String passwordHash;
 @Column(nullable=false) public String fullName;
 @Enumerated(EnumType.STRING) @Column(nullable=false) public Role role=Role.EMPLOYEE;
 public enum Role { EMPLOYEE, MANAGER, ADMIN }
}
