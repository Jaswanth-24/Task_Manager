package com.project.taskmanager.dto.response;

public record LoginResponse (
        String token,
        String email,
        String name
){
}
