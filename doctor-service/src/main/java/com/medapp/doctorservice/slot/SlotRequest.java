package com.medapp.doctorservice.slot;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public record SlotRequest(@NotNull LocalDateTime startTime, @NotNull LocalDateTime endTime) {
}