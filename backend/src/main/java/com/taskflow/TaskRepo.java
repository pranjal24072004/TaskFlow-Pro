package com.taskflow;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface TaskRepo extends JpaRepository<Task, Long> {
    List<Task> findByOwnerIdAndProjectIsNullOrderByIdDesc(Long ownerId);
    Optional<Task> findByIdAndOwnerIdAndProjectIsNull(Long id, Long ownerId);
    List<Task> findByProjectIdOrderByIdDesc(Long projectId);
    Optional<Task> findByIdAndProjectId(Long id, Long projectId);
    boolean existsByProjectIdAndOwnerId(Long projectId, Long ownerId);
}
