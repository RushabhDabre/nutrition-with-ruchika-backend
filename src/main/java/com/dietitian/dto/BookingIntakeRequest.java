package com.dietitian.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

@Getter
@Setter
public class BookingIntakeRequest {

    @NotBlank
    private String name;

    @NotNull
    @Min(1) @Max(120)
    private Integer age;

    @NotBlank
    private String gender;

    @NotNull
    @Positive
    private Double weightKg;

    @NotNull
    @Positive
    private Double heightCm;

    @NotBlank
    private String goal;

    @NotBlank
    @Pattern(regexp = "^[0-9+\\-\\s]{7,15}$", message = "Enter a valid phone number")
    private String phone;

    @NotBlank
    @Email
    private String email;

    @NotBlank
    private String city;

    @NotBlank
    private String dietType;

    private String medication; // optional

    @NotNull
    private LocalDate bookingDate;

    @NotNull
    private LocalTime slotStartTime;
}
