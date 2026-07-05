package com.project.taskmanager.dto.request;

import com.project.taskmanager.entity.Status;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record CreateTask(
        @NotBlank(message = "title must not be blank")
        @Size(max = 200, message = "title must be at most 200 characters")
        String title,

        @Size(max = 1000, message = "description must be at most 1000 characters")
        String description,

        @NotNull(message = "dueDate is required")
        @FutureOrPresent(message = "dueDate must not be in the past")
        LocalDateTime dueDate,


        Status status) {
}
