package com.dietitian.models.availabilitymodels;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalTime;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "weekly_schedule")
public class WeeklySchedule {

    @Id
    private UUID id;

    private boolean mondayActive = true;
    private boolean tuesdayActive = true;
    private boolean wednesdayActive = true;
    private boolean thursdayActive = true;
    private boolean fridayActive = true;
    private boolean saturdayActive = true;
    private boolean sundayActive = false;

    private LocalTime dayStartTime = LocalTime.of(9, 0);
    private LocalTime dayEndTime = LocalTime.of(17, 0);

    private LocalDateTime updatedAt;
}
