package com.nightowl.devtrack.repository;

import com.nightowl.devtrack.entity.Task;
import com.nightowl.devtrack.entity.TaskStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findAllByOrderByIdAsc();

    List<Task> findByStatusOrderByIdAsc(TaskStatus status);

    List<Task> findByProjectIdOrderByIdAsc(Long projectId);

    long countByProjectId(Long projectId);

    long countByProjectIdAndStatus(Long projectId, TaskStatus status);

    boolean existsByProjectIdAndStatus(Long projectId, TaskStatus status);

    boolean existsByProjectIdAndTitleIgnoreCase(Long projectId, String title);

    boolean existsByProjectIdAndTitleIgnoreCaseAndIdNot(Long projectId, String title, Long id);
}
