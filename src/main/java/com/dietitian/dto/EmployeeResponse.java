package com.dietitian.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record EmployeeResponse(
    UUID id,
    String username,
    String displayName,
    String email,
    String phone,
    String role,
    boolean active,
    List<String> permissions,
    long assignedClientCount,
    LocalDateTime createdAt
) {}
