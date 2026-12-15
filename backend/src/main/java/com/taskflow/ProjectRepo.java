package com.taskflow;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface ProjectRepo extends JpaRepository<Project, Long> {
    @Query("select distinct p from Project p join p.members m where m.id = :userId order by p.id desc")
    List<Project> findForMember(@Param("userId") Long userId);
}
