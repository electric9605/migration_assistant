package com.migration.assistant.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import com.migration.assistant.dto.DeadlineResult;
import com.migration.assistant.dto.QuestionnaireData;
import com.migration.assistant.model.DayType;
import com.migration.assistant.model.RoadmapItem;
import com.migration.assistant.model.RoadmapRule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RoadmapBuilderTests {

	private final LocalDate today = LocalDate.of(2026, 12, 16);
	private final Clock clock = Clock.fixed(today.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
	private final RoadmapRule preparation = new RoadmapRule("11.1", "Без ВНЖ, более 36 месяцев",
			"Подготовить документы", 30, DayType.CALENDAR, "Возникновение основания");
	private final RoadmapRule submission = new RoadmapRule("11.2", "Без ВНЖ, более 36 месяцев",
			"Подать заявление", 10, DayType.WORKING, "Готовность комплекта");
	private final RoadmapRule annual = new RoadmapRule("11.3", "Есть ВНЖ",
			"Подтвердить проживание", 60, DayType.CALENDAR, "Годовщина выдачи");
	private final RuleCatalog catalog = mock(RuleCatalog.class);
	private final RoadmapBuilder builder = new RoadmapBuilder(catalog, new DeadlineCalculator(clock), clock);

	@BeforeEach
	void provideRules() {
		when(catalog.getRules()).thenReturn(List.of(preparation, submission, annual));
	}

	@ParameterizedTest
	@ValueSource(ints = {0, 36})
	void emptyRoadmapHasCreationDateAndRequiresNoCalculations(int months) {
		var calculator = mock(DeadlineCalculator.class);
		var data = new QuestionnaireData(false, months, null, null, null, null);
		var roadmap = new RoadmapBuilder(catalog, calculator, clock).build(data);
		assertEquals(today, roadmap.getCreationDate());
		assertTrue(roadmap.getItems().isEmpty());
		verifyNoInteractions(calculator);
	}

	@Test
	void thirtySevenMonthsProducesTwoOrderedItemsWithSeparateDeadlines() {
		var ground = LocalDate.of(2026, 12, 8);
		var ready = LocalDate.of(2026, 12, 18);
		var roadmap = builder.build(new QuestionnaireData(false, 37, null, ground, ready, null));
		assertEquals(today, roadmap.getCreationDate());
		var items = roadmap.getItems();
		assertEquals(List.of(1, 2), items.stream().map(RoadmapItem::getPosition).toList());
		assertSame(preparation, items.getFirst().getRule());
		assertEquals(ground, items.getFirst().getReferenceDate());
		assertEquals(LocalDate.of(2027, 1, 7), items.getFirst().getDueDate());
		assertSame(submission, items.getLast().getRule());
		assertEquals(ready, items.getLast().getReferenceDate());
		assertEquals(LocalDate.of(2027, 1, 1), items.getLast().getDueDate());
	}

	@Test
	void permitProducesOnlyAnnualItemStartingAtPositionOne() {
		var issued = LocalDate.of(2025, 12, 15);
		var items = builder.build(new QuestionnaireData(true, null, null, null, null, issued)).getItems();
		assertEquals(1, items.size());
		var item = items.getFirst();
		assertEquals(1, item.getPosition());
		assertSame(annual, item.getRule());
		assertEquals(LocalDate.of(2026, 12, 15), item.getReferenceDate());
		assertEquals(LocalDate.of(2027, 2, 13), item.getDueDate());
	}

	@Test
	void missingReadyDateDoesNotAffectPreparationDeadline() {
		var items = builder.build(new QuestionnaireData(false, 60, null, today, null, null)).getItems();
		assertEquals(2, items.size());
		assertEquals(LocalDate.of(2027, 1, 15), items.getFirst().getDueDate());
		assertNull(items.getFirst().getExplanation());
		assertRelativeTerm(items.getLast(), submission);
	}

	@Test
	void missingApplicationDatesKeepBothRelativeTerms() {
		var items = builder.build(new QuestionnaireData(false, 37, null, null, null, null)).getItems();
		assertEquals(2, items.size());
		assertRelativeTerm(items.getFirst(), preparation);
		assertRelativeTerm(items.getLast(), submission);
	}

	@Test
	void missingIssueDateKeepsAnnualTerm() {
		var items = builder.build(new QuestionnaireData(true, null, null, null, null, null)).getItems();
		assertEquals(1, items.size());
		assertRelativeTerm(items.getFirst(), annual);
	}

	@Test
	void forwardsCalculatorExplanationEvenWhenDueDateIsKnown() {
		var data = new QuestionnaireData(true, null, null, null, null, today.minusYears(1));
		var calculator = mock(DeadlineCalculator.class);
		var dates = new DeadlineResult(today, today.plusDays(60), "Пояснение к сроку");
		when(calculator.calculate(annual, data)).thenReturn(dates);
		var roadmap = new RoadmapBuilder(catalog, calculator, clock).build(data);
		assertEquals(dates.explanation(), roadmap.getItems().getFirst().getExplanation());
		verify(calculator, only()).calculate(annual, data);
	}

	@Test
	void repeatedBuildsShareRulesButNotRoadmapsOrItems() {
		var data = new QuestionnaireData(false, 37, null, today, today, null);
		var first = builder.build(data);
		var second = builder.build(data);
		assertNotSame(first, second);
		assertNotSame(first.getItems().getFirst(), second.getItems().getFirst());
		assertSame(first.getItems().getFirst().getRule(), second.getItems().getFirst().getRule());
		first.clearItems();
		assertEquals(2, second.getItems().size());
	}

	private void assertRelativeTerm(RoadmapItem item, RoadmapRule rule) {
		assertSame(rule, item.getRule());
		assertNull(item.getReferenceDate());
		assertNull(item.getDueDate());
		assertFalse(item.getExplanation().isBlank());
	}
}
