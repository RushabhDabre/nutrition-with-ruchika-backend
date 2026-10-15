package com.dietitian.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import java.util.UUID;

public record AssignClientRequest(
    @NotEmpty List<UUID> bookingIds
) {}
