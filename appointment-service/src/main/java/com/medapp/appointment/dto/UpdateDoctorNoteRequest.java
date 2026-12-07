package com.medapp.appointment.dto;

import jakarta.validation.constraints.Size;

public record UpdateDoctorNoteRequest(@Size(max = 4000) String note) {
}
