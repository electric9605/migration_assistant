package com.migration.assistant.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import com.migration.assistant.dto.DeadlineResult;
import com.migration.assistant.dto.QuestionnaireData;
import com.migration.assistant.model.DayType;
import com.migration.assistant.model.RoadmapRule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class DeadlineCalculatorTests {

	private final RoadmapRule preparation = new RoadmapRule("11.1", "Без ВНЖ", "Подготовить документы",
			30, DayType.CALENDAR, "Возникновение основания");
	private final RoadmapRule submission = new RoadmapRule("11.2", "Без ВНЖ", "Подать заявление",
			10, DayType.WORKING, "Готовность комплекта");
	private final RoadmapRule annual = new RoadmapRule("11.3", "Есть ВНЖ", "Подтвердить проживание",
			60, DayType.CALENDAR, "Годовщина выдачи");

	private DeadlineCalculator on(LocalDate date) {
		return new DeadlineCalculator(Clock.fixed(date.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC));
	}

	@ParameterizedTest
	@CsvSource({
			"2026-12-08, 2027-01-07",
			"2024-02-01, 2024-03-02",
			"2025-02-01, 2025-03-03"
	})
	void calendarDaysExcludeGroundDate(LocalDate ground, LocalDate due) {
		var data = new QuestionnaireData(false, 37, null, ground, null, null);
		assertEquals(new DeadlineResult(ground, due, null), on(ground).calculate(preparation, data));
	}

	@ParameterizedTest
	@CsvSource({
			"2026-12-04, 2026-12-18",
			"2026-12-05, 2026-12-18",
			"2026-12-18, 2027-01-01"
	})
	void workingDaysSkipOnlyWeekends(LocalDate ready, LocalDate due) {
		var data = new QuestionnaireData(false, 37, null, null, ready, null);
		assertEquals(new DeadlineResult(ready, due, null), on(ready).calculate(submission, data));
	}

	@Test
	void overdueDatesAreRetainedAndTodayIsNotOverdue() {
		var data = new QuestionnaireData(false, 37, null, LocalDate.of(2026, 11, 18),
				LocalDate.of(2026, 12, 4), null);
		LocalDate due = LocalDate.of(2026, 12, 18);
		for (var rule : List.of(preparation, submission)) {
			assertNull(on(due).calculate(rule, data).explanation());
			var late = on(due.plusDays(1)).calculate(rule, data);
			assertEquals(due, late.dueDate());
			assertEquals("Срок истёк", late.explanation());
		}
	}

	@ParameterizedTest
	@CsvSource({
			"2025-01-10, 2025-01-11, 2026-01-10, 2026-03-11",
			"2025-01-10, 2026-03-11, 2026-01-10, 2026-03-11",
			"2025-01-10, 2026-03-12, 2027-01-10, 2027-03-11",
			"2019-12-15, 2026-01-05, 2025-12-15, 2026-02-13",
			"2024-02-29, 2025-02-28, 2025-02-28, 2025-04-29",
			"2024-02-29, 2027-04-30, 2028-02-29, 2028-04-29"
	})
	void selectsFirstUnexpiredAnnualDeadline(LocalDate issued, LocalDate today, LocalDate anniversary,
			LocalDate due) {
		var data = new QuestionnaireData(true, null, null, null, null, issued);
		assertEquals(new DeadlineResult(anniversary, due, null), on(today).calculate(annual, data));
	}

	@Test
	void missingDatesLeaveOnlyRelativeTermAndExplanation() {
		var calculator = on(LocalDate.of(2026, 12, 16));
		for (var rule : List.of(preparation, submission, annual)) {
			boolean permit = rule == annual;
			var data = new QuestionnaireData(permit, permit ? null : 37, null, null, null, null);
			var result = calculator.calculate(rule, data);
			assertNull(result.referenceDate());
			assertNull(result.dueDate());
			assertFalse(result.explanation().isBlank());
		}
	}
}
