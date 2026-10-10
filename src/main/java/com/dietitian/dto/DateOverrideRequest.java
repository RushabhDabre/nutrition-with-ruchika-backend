package com.dietitian.dto;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;
public record DateOverrideRequest(
    LocalDate date, boolean fullDayBlocked,
    Set<LocalTime> blockedSlots, String reason
) {}
