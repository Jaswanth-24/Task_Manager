package com.project.taskmanager.repository;

import com.project.taskmanager.dto.response.TaskResponse;
import com.project.taskmanager.entity.Task;
import com.project.taskmanager.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TaskRepository extends JpaRepository<Task, UUID> {
    List<Task> findByUser(User user);
    Optional<Task> findByIdAndUser(UUID id, User user);
}
