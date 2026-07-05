package com.project.taskmanager.service;

import com.project.taskmanager.dto.request.CreateTask;
import com.project.taskmanager.dto.request.UpdateTask;
import com.project.taskmanager.dto.response.TaskResponse;
import com.project.taskmanager.entity.Status;
import com.project.taskmanager.entity.Task;
import com.project.taskmanager.entity.User;
import com.project.taskmanager.exception.TaskNotFoundException;
import com.project.taskmanager.repository.TaskRepository;
import com.project.taskmanager.repository.UserRepository;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@AllArgsConstructor
public class TaskService {

    private final UserRepository userRepository;
    private final TaskRepository taskRepository;

    public TaskResponse createTask(@Valid CreateTask request) {
        User user = getCurrentUser();
        Task task = Task.builder()
                .user(user)
                .title(request.title())
                .description(request.description())
                .dueDate(request.dueDate())
                .status(request.status() != null ? request.status() : Status.PENDING)
                .build();
        return toResponse(taskRepository.save(task));

    }

    private TaskResponse toResponse(Task save) {
        return new TaskResponse(
                save.getId(),
                save.getTitle(),
                save.getDescription(),
                save.getDueDate(),
                save.getStatus(),
                save.getCreatedAt(),
                save.getUpdatedAt()
        );
    }

    public List<TaskResponse> getAllTasks() {
        User user = getCurrentUser();
        return taskRepository.findByUser(user).stream()
                .map(this::toResponse)
                .toList();
    }

    public TaskResponse getTaskById(UUID id) {
        return toResponse(findUserTask(id));
    }

    private User getCurrentUser() {
        String email =  SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }

    private Task findUserTask(UUID id) {
        User user = getCurrentUser();
        return taskRepository.findByIdAndUser(id,user)
                .orElseThrow(() -> new TaskNotFoundException("Task not found"));
    }

    public TaskResponse updateTask(UUID id, @Valid UpdateTask request) {
        Task task = findUserTask(id);
        task.setTitle(request.title());
        task.setDescription(request.description());
        task.setDueDate(request.dueDate());
        task.setStatus(request.status());
        return toResponse(taskRepository.save(task));
    }

    public void deleteTask(UUID id) {
        Task task = findUserTask(id);
        taskRepository.delete(task);
    }

    public TaskResponse completeTask(UUID id) {
        Task task = findUserTask(id);
        task.setStatus(Status.COMPLETED);
        return toResponse(taskRepository.save(task));
    }
}
