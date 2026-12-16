package com.migration.assistant.dto;

import java.time.LocalDate;

public record DeadlineResult(LocalDate referenceDate, LocalDate dueDate, String explanation) {
}
