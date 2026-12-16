package com.migration.assistant.dto;

import java.time.LocalDate;

public record QuestionnaireData(Boolean hasPermit, Integer residenceMonths, String applicationGround,
		LocalDate groundDate, LocalDate documentsReadyDate, LocalDate permitIssueDate) {
}
