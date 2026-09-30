package com.dietitian.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreateConsultationPlanRequest {

    @NotBlank
    @Size(max = 100)
    private String name;

    @Min(1)
    private Integer priceInr;

    @NotBlank
    @Size(max = 1000)
    private String description;

    @Size(max = 1000)
    private String imageUrl;
}
