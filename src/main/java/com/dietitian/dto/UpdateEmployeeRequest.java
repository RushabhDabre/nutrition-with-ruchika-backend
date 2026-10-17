package com.dietitian.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record UpdateEmployeeRequest(
    @NotBlank @Size(min = 2, max = 100) String displayName,
    String email,
    String phone,
    Boolean active,
    List<String> permissions
) {}
