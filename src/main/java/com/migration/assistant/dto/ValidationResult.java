package com.migration.assistant.dto;

import java.util.List;

public record ValidationResult(QuestionnaireData normalizedData, List<String> errors) {

	public ValidationResult {
		errors = List.copyOf(errors);
		if ((normalizedData != null) != errors.isEmpty()) {
			throw new IllegalArgumentException("Ожидаются либо нормализованные данные, либо ошибки");
		}
	}
}
