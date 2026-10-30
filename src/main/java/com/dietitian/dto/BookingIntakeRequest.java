package com.dietitian.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;

@Getter
@Setter
public class BookingIntakeRequest {

    @NotBlank(message = "Full name is required")
    private String name;

    private Integer age;

    private String gender;

    private Double weightKg;

    private Double heightCm;

    @NotBlank(message = "Please select or enter your health goal")
    private String goal;

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^[0-9+\\-\\s]{7,15}$", message = "Enter a valid phone number")
    private String phone;

    @NotBlank(message = "Email is required")
    @Email(message = "Enter a valid email address")
    private String email;

    private String city;

    private String dietType;

    private String medication; // optional

    @NotNull(message = "Booking date is required")
    private LocalDate bookingDate;

    @NotNull(message = "Slot time is required")
    private LocalTime slotStartTime;
}
