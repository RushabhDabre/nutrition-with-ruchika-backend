package com.dietitian.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateEmployeeRequest(
    @NotBlank @Size(min = 3, max = 50) String username,
    @NotBlank @Size(min = 6, max = 100) String password,
    @NotBlank @Size(min = 2, max = 100) String displayName,
    String email,
    String phone,
    List<String> permissions
) {}
