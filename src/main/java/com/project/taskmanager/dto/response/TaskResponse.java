package com.project.taskmanager.dto.response;

import com.project.taskmanager.entity.Status;

import java.time.LocalDateTime;
import java.util.UUID;

public record TaskResponse(
        UUID id,
        String title,
        String description,
        LocalDateTime dueDate,
        Status status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
