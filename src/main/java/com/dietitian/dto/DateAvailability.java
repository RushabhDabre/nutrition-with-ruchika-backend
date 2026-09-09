package com.dietitian.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * One calendar day's worth of slots - the shape a multi-day date-tab
 * picker needs (e.g. "show the next 7 days, each with its own slots").
 */
public record DateAvailability(LocalDate date, List<SlotAvailability> slots) {}
