package com.dietitian.controller.availabilitycontroller;

import com.dietitian.dto.DateOverrideRequest;
import com.dietitian.dto.WeeklyScheduleRequest;
import com.dietitian.models.availabilitymodels.DateOverride;
import com.dietitian.models.availabilitymodels.WeeklySchedule;
import com.dietitian.service.availabilityservice.AvailabilityService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin/availability")
public class AvailabilityController {

    private final AvailabilityService availabilityService;

    public AvailabilityController(AvailabilityService availabilityService) {
        this.availabilityService = availabilityService;
    }

    @GetMapping("/weekly-schedule")
    public ResponseEntity<WeeklySchedule> getWeeklySchedule() {
        return ResponseEntity.ok(availabilityService.getWeeklySchedule());
    }

    @PutMapping("/weekly-schedule")
    public ResponseEntity<WeeklySchedule> updateWeeklySchedule(@RequestBody WeeklyScheduleRequest request) {
        return ResponseEntity.ok(availabilityService.updateWeeklySchedule(request));
    }

    @GetMapping("/date-overrides")
    public ResponseEntity<List<DateOverride>> getDateOverrides(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(availabilityService.getDateOverrides(from, to));
    }

    @PostMapping("/date-overrides")
    public ResponseEntity<DateOverride> upsertDateOverride(@RequestBody DateOverrideRequest request) {
        return ResponseEntity.ok(availabilityService.upsertDateOverride(request));
    }

    @DeleteMapping("/date-overrides/{date}")
    public ResponseEntity<Void> deleteDateOverride(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        availabilityService.deleteDateOverride(date);
        return ResponseEntity.ok().build();
    }
}
