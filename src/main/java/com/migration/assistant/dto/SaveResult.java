package com.migration.assistant.dto;

import java.util.List;

public record SaveResult(boolean saved, List<String> errors) {

	public SaveResult {
		errors = List.copyOf(errors);
		if (saved != errors.isEmpty()) {
			throw new IllegalArgumentException("Ожидается либо подтверждение сохранения, либо ошибки");
		}
	}
}
