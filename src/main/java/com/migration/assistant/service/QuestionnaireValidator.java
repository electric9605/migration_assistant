package com.migration.assistant.service;

import java.util.ArrayList;
import java.util.List;

import com.migration.assistant.dto.QuestionnaireData;
import com.migration.assistant.dto.ValidationResult;
import org.springframework.stereotype.Component;

@Component
public class QuestionnaireValidator {

	public ValidationResult validateAndNormalize(QuestionnaireData data) {
		if (data == null) {
			return new ValidationResult(null, List.of("Данные анкеты не переданы."));
		}

		if (Boolean.TRUE.equals(data.hasPermit())) {
			var normalized = new QuestionnaireData(true, null, null, null, null, data.permitIssueDate());
			return new ValidationResult(normalized, List.of());
		}

		List<String> errors = new ArrayList<>();
		if (data.hasPermit() == null) {
			errors.add("Укажите, есть ли у вас ВНЖ.");
		}
		Integer months = data.residenceMonths();
		if (months == null && Boolean.FALSE.equals(data.hasPermit())) {
			errors.add("Укажите планируемый срок проживания в месяцах.");
		} else if (months != null && months < 0) {
			errors.add("Срок проживания не может быть отрицательным.");
		}
		if (!errors.isEmpty()) {
			return new ValidationResult(null, errors);
		}

		String ground = data.applicationGround();
		var normalized = new QuestionnaireData(false, months, ground != null && ground.isBlank() ? null : ground,
				data.groundDate(), data.documentsReadyDate(), null);
		return new ValidationResult(normalized, List.of());
	}
}
