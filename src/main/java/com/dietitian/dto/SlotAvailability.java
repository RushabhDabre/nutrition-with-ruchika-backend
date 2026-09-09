package com.dietitian.dto;

import java.time.LocalTime;

/**
 * One hourly slot and whether it's still bookable.
 * `available = false` means it's CONFIRMED, or PENDING within the active
 * hold window (someone else is likely mid-checkout) - see
 * BookingService.PENDING_HOLD_MINUTES.
 * `label` is a pre-formatted display string ("9:00 AM") so the frontend
 * doesn't need its own AM/PM formatting logic.
 */
public record SlotAvailability(LocalTime time, String label, boolean available) {}
