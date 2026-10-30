package com.dietitian.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ClinicalIntakeUpdateRequest {
    private Integer age;
    private String gender;
    private Double weightKg;
    private Double heightCm;
    private String city;
    private String dietType;
    private String medication;
}
