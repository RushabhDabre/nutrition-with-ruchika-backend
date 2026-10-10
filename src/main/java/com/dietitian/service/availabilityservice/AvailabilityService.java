package com.dietitian.service.availabilityservice;

import com.dietitian.dto.DateOverrideRequest;
import com.dietitian.dto.WeeklyScheduleRequest;
import com.dietitian.models.availabilitymodels.DateOverride;
import com.dietitian.models.availabilitymodels.WeeklySchedule;
import com.dietitian.repository.availabilityrepository.DateOverrideRepository;
import com.dietitian.repository.availabilityrepository.WeeklyScheduleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class AvailabilityService {

    private final WeeklyScheduleRepository weeklyScheduleRepository;
    private final DateOverrideRepository dateOverrideRepository;
    
    // As per BookingService, hardcoded slots
    private static final List<LocalTime> SLOT_TIMES = List.of(
            LocalTime.of(9, 0), LocalTime.of(10, 0), LocalTime.of(11, 0),
            LocalTime.of(12, 0), LocalTime.of(13, 0), LocalTime.of(14, 0),
            LocalTime.of(15, 0), LocalTime.of(16, 0), LocalTime.of(17, 0));

    private final UUID SINGLETON_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    public AvailabilityService(WeeklyScheduleRepository weeklyScheduleRepository,
                               DateOverrideRepository dateOverrideRepository) {
        this.weeklyScheduleRepository = weeklyScheduleRepository;
        this.dateOverrideRepository = dateOverrideRepository;
    }

    public WeeklySchedule getWeeklySchedule() {
        return weeklyScheduleRepository.findById(SINGLETON_ID).orElseGet(() -> {
            WeeklySchedule schedule = new WeeklySchedule();
            schedule.setId(SINGLETON_ID);
            schedule.setUpdatedAt(LocalDateTime.now());
            return weeklyScheduleRepository.save(schedule);
        });
    }

    @Transactional
    public WeeklySchedule updateWeeklySchedule(WeeklyScheduleRequest request) {
        WeeklySchedule schedule = getWeeklySchedule();
        schedule.setMondayActive(request.mondayActive());
        schedule.setTuesdayActive(request.tuesdayActive());
        schedule.setWednesdayActive(request.wednesdayActive());
        schedule.setThursdayActive(request.thursdayActive());
        schedule.setFridayActive(request.fridayActive());
        schedule.setSaturdayActive(request.saturdayActive());
        schedule.setSundayActive(request.sundayActive());
        schedule.setDayStartTime(request.dayStartTime() != null ? request.dayStartTime() : LocalTime.of(9, 0));
        schedule.setDayEndTime(request.dayEndTime() != null ? request.dayEndTime() : LocalTime.of(17, 0));
        schedule.setUpdatedAt(LocalDateTime.now());
        return weeklyScheduleRepository.save(schedule);
    }

    public List<DateOverride> getDateOverrides(LocalDate from, LocalDate to) {
        return dateOverrideRepository.findByDateBetweenOrderByDateAsc(from, to);
    }

    @Transactional
    public DateOverride upsertDateOverride(DateOverrideRequest request) {
        DateOverride override = dateOverrideRepository.findByDate(request.date()).orElseGet(() -> {
            DateOverride newOverride = new DateOverride();
            newOverride.setDate(request.date());
            newOverride.setCreatedAt(LocalDateTime.now());
            return newOverride;
        });
        override.setFullDayBlocked(request.fullDayBlocked());
        override.setBlockedSlots(request.blockedSlots());
        override.setReason(request.reason());
        return dateOverrideRepository.save(override);
    }

    @Transactional
    public void deleteDateOverride(LocalDate date) {
        dateOverrideRepository.deleteByDate(date);
    }

    public boolean isDayActiveInWeeklySchedule(LocalDate date) {
        WeeklySchedule schedule = getWeeklySchedule();
        DayOfWeek day = date.getDayOfWeek();
        return switch (day) {
            case MONDAY -> schedule.isMondayActive();
            case TUESDAY -> schedule.isTuesdayActive();
            case WEDNESDAY -> schedule.isWednesdayActive();
            case THURSDAY -> schedule.isThursdayActive();
            case FRIDAY -> schedule.isFridayActive();
            case SATURDAY -> schedule.isSaturdayActive();
            case SUNDAY -> schedule.isSundayActive();
        };
    }

    public Set<LocalTime> getBlockedSlotsForDate(LocalDate date) {
        DateOverride override = dateOverrideRepository.findByDate(date).orElse(null);
        if (override != null && override.isFullDayBlocked()) {
            return Set.copyOf(SLOT_TIMES);
        }
        
        boolean isActive = isDayActiveInWeeklySchedule(date);
        if (!isActive) {
            return Set.copyOf(SLOT_TIMES);
        }
        
        if (override != null && override.getBlockedSlots() != null) {
            return Set.copyOf(override.getBlockedSlots());
        }
        
        return Collections.emptySet();
    }
}
