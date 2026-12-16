package com.migration.assistant.model;

import java.time.LocalDate;

import com.migration.assistant.dto.DeadlineResult;
import com.migration.assistant.dto.QuestionnaireData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class DomainModelTests {

	private final LocalDate today = LocalDate.of(2026, 12, 8);
	private final QuestionnaireData data = new QuestionnaireData(false, 37, null, today, null, null);
	private final RoadmapRule preparation = new RoadmapRule("11.1", "Без ВНЖ, более 36 месяцев",
			"Подготовить документы", 30, DayType.CALENDAR, "Возникновение основания");
	private final RoadmapRule submission = new RoadmapRule("11.2", "Без ВНЖ, более 36 месяцев",
			"Подать заявление", 10, DayType.WORKING, "Готовность комплекта");

	@Test
	void firstSaveCreatesOnlyQuestionnaire() {
		Citizen citizen = new Citizen();
		assertNull(citizen.getQuestionnaire());
		citizen.saveQuestionnaire(data);
		assertEquals(data, citizen.getQuestionnaire().getData());
		assertNull(citizen.getQuestionnaire().getRoadmap());
	}

	@Test
	void equalValuesKeepExistingQuestionnaireAndItems() {
		Citizen citizen = new Citizen();
		citizen.saveQuestionnaire(data);
		Questionnaire questionnaire = citizen.getQuestionnaire();
		Roadmap roadmap = populatedRoadmap();
		questionnaire.replaceRoadmap(roadmap);
		citizen.saveQuestionnaire(new QuestionnaireData(false, 37, null, today, null, null));
		assertSame(questionnaire, citizen.getQuestionnaire());
		assertSame(roadmap, questionnaire.getRoadmap());
		assertEquals(2, roadmap.getItems().size());
	}

	@Test
	void changingOnlyOptionalFieldInvalidatesRoadmap() {
		Questionnaire questionnaire = new Questionnaire(data);
		Roadmap old = populatedRoadmap();
		questionnaire.replaceRoadmap(old);
		QuestionnaireData changed = new QuestionnaireData(false, 37, "Работа", today, null, null);
		questionnaire.updateIfChanged(changed);
		assertEquals(changed, questionnaire.getData());
		assertNull(questionnaire.getRoadmap());
		assertTrue(old.getItems().isEmpty());
	}

	@ParameterizedTest
	@CsvSource({",37", "false,", "false,-1"})
	void invalidUpdateLeavesStateIntact(Boolean permit, Integer months) {
		Questionnaire questionnaire = new Questionnaire(data);
		Roadmap roadmap = populatedRoadmap();
		questionnaire.replaceRoadmap(roadmap);
		var invalid = new QuestionnaireData(permit, months, null, null, null, null);
		assertThrows(IllegalArgumentException.class, () -> questionnaire.updateIfChanged(invalid));
		assertEquals(data, questionnaire.getData());
		assertSame(roadmap, questionnaire.getRoadmap());
		assertEquals(2, roadmap.getItems().size());
	}

	@ParameterizedTest
	@CsvSource({"false,0,false", "false,36,false", "false,37,true", "false,60,true", "true,,false"})
	void rulesRespectPermitAndResidenceThreshold(boolean permit, Integer months, boolean needsApplication) {
		var annual = new RoadmapRule("11.3", "Есть ВНЖ", "Подтвердить проживание",
				60, DayType.CALENDAR, "Годовщина выдачи");
		var answers = new QuestionnaireData(permit, months, null, null, null, null);
		assertEquals(needsApplication, preparation.matches(answers));
		assertEquals(needsApplication, submission.matches(answers));
		assertEquals(permit, annual.matches(answers));
	}

	@Test
	void itemsHaveOrderedPositionsAndPersonalDeadlines() {
		Roadmap roadmap = populatedRoadmap();
		var items = roadmap.getItems();
		assertEquals(today, roadmap.getCreationDate());
		assertEquals(1, items.getFirst().getPosition());
		assertSame(preparation, items.getFirst().getRule());
		assertEquals(today, items.getFirst().getReferenceDate());
		assertEquals(LocalDate.of(2027, 1, 7), items.getFirst().getDueDate());
		assertEquals(2, items.getLast().getPosition());
		assertNull(items.getLast().getReferenceDate());
		assertNull(items.getLast().getDueDate());
		assertEquals("Дата готовности неизвестна", items.getLast().getExplanation());
		assertEquals(10, items.getLast().getRule().getDays());
		assertEquals(DayType.WORKING, items.getLast().getRule().getDayType());
		assertThrows(UnsupportedOperationException.class, items::clear);
	}

	private Roadmap populatedRoadmap() {
		Roadmap roadmap = new Roadmap(today);
		roadmap.addItem(preparation, new DeadlineResult(today, LocalDate.of(2027, 1, 7), null), null);
		String reason = "Дата готовности неизвестна";
		roadmap.addItem(submission, new DeadlineResult(null, null, reason), reason);
		return roadmap;
	}
}
