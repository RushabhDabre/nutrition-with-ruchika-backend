package com.dietitian.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

@Getter
@Setter
public class CreateManualClientRequest {

    @NotBlank(message = "Name is required")
    private String name;

    @NotBlank(message = "Phone number is required")
    private String phone;

    private String email;
    private Integer age;
    private String gender;
    private Double weightKg;
    private Double heightCm;
    private String city;
    private String goal;
    private String dietType;
    private String medication;
    private String clinicalNotes;
    private String driveFolderUrl;
    private LocalDate bookingDate;
    private LocalTime slotStartTime;
    private Boolean markMeetingCompleted = true;
}
