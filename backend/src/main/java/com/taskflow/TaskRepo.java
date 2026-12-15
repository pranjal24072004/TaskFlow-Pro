package com.taskflow;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface TaskRepo extends JpaRepository<Task,Long> { List<Task> findByOwnerIdOrderByIdDesc(Long id); Optional<Task> findByIdAndOwnerId(Long id, Long ownerId); }
