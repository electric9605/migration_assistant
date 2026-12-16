package com.migration.assistant.service;

import java.time.LocalDate;
import java.util.List;

import com.migration.assistant.dto.QuestionnaireData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class QuestionnaireValidatorTests {

	private final QuestionnaireValidator validator = new QuestionnaireValidator();
	private final LocalDate leapDay = LocalDate.of(2024, 2, 29);

	@Test
	void permitWithLeapDayIssueDateIsValid() {
		assertValid(new QuestionnaireData(true, null, null, null, null, leapDay));
	}

	@Test
	void permitDoesNotRequireIssueDate() {
		assertValid(new QuestionnaireData(true, null, null, null, null, null));
	}

	@Test
	void applicationPreservesGroundAndBothDates() {
		assertValid(new QuestionnaireData(false, 60, "Работа", leapDay, leapDay.plusDays(10), null));
	}

	@ParameterizedTest
	@ValueSource(ints = {0, 36, 37, Integer.MAX_VALUE})
	void nonNegativeMonthsAreValidWithoutOptionalFields(int months) {
		assertValid(new QuestionnaireData(false, months, null, null, null, null));
	}

	@Test
	void missingQuestionnaireReturnsError() {
		var result = validator.validateAndNormalize(null);
		assertNull(result.normalizedData());
		assertEquals(List.of("Данные анкеты не переданы."), result.errors());
	}

	@Test
	void missingPermitFlagDoesNotMakeMonthsRequired() {
		var result = validator.validateAndNormalize(new QuestionnaireData(null, null, null, null, null, null));
		assertNull(result.normalizedData());
		assertEquals(List.of("Укажите, есть ли у вас ВНЖ."), result.errors());
	}

	@Test
	void missingMonthsWithoutPermitIsAnError() {
		var result = validator.validateAndNormalize(new QuestionnaireData(false, null, null, null, null, null));
		assertNull(result.normalizedData());
		assertEquals(List.of("Укажите планируемый срок проживания в месяцах."), result.errors());
	}

	@ParameterizedTest
	@ValueSource(ints = {-1, Integer.MIN_VALUE})
	void negativeMonthsAreRejected(int months) {
		var result = validator.validateAndNormalize(new QuestionnaireData(false, months, null, null, null, null));
		assertNull(result.normalizedData());
		assertEquals(List.of("Срок проживания не может быть отрицательным."), result.errors());
	}

	@Test
	void missingFlagAndNegativeMonthsProduceBothErrors() {
		var input = new QuestionnaireData(null, -1, "Работа", leapDay, null, null);
		var result = validator.validateAndNormalize(input);
		assertNull(result.normalizedData());
		assertEquals(List.of("Укажите, есть ли у вас ВНЖ.", "Срок проживания не может быть отрицательным."),
				result.errors());
		assertEquals(new QuestionnaireData(null, -1, "Работа", leapDay, null, null), input);
	}

	@Test
	void permitClearsAllApplicationFieldsWithoutChangingInput() {
		var input = new QuestionnaireData(true, -1, "Работа", leapDay, leapDay, leapDay);
		var result = validator.validateAndNormalize(input);
		assertTrue(result.errors().isEmpty());
		assertEquals(new QuestionnaireData(true, null, null, null, null, leapDay), result.normalizedData());
		assertEquals(new QuestionnaireData(true, -1, "Работа", leapDay, leapDay, leapDay), input);
	}

	@Test
	void applicationClearsIssueDateAndPreservesIndependentOptionalDates() {
		var input = new QuestionnaireData(false, 37, null, null, leapDay, leapDay);
		var result = validator.validateAndNormalize(input);
		assertEquals(new QuestionnaireData(false, 37, null, null, leapDay, null), result.normalizedData());
		assertEquals(leapDay, input.permitIssueDate());
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = "   ")
	void absentGroundDoesNotDiscardGroundDate(String ground) {
		var input = new QuestionnaireData(false, 37, ground, leapDay, null, null);
		var result = validator.validateAndNormalize(input);
		assertEquals(new QuestionnaireData(false, 37, null, leapDay, null, null), result.normalizedData());
	}

	private void assertValid(QuestionnaireData data) {
		var result = validator.validateAndNormalize(data);
		assertTrue(result.errors().isEmpty());
		assertEquals(data, result.normalizedData());
	}
}
