package com.dietitian.dto;

import com.dietitian.models.bookingmodels.MeetingStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MeetingStatusRequest {
    @NotNull
    private MeetingStatus status;
}
