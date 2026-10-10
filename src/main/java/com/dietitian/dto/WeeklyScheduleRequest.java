package com.dietitian.dto;
import java.time.LocalTime;
public record WeeklyScheduleRequest(
    boolean mondayActive, boolean tuesdayActive, boolean wednesdayActive,
    boolean thursdayActive, boolean fridayActive, boolean saturdayActive,
    boolean sundayActive, LocalTime dayStartTime, LocalTime dayEndTime
) {}
