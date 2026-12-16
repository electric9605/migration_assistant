package com.migration.assistant.model;

import java.time.LocalDate;
import java.util.List;

import com.migration.assistant.dto.DeadlineResult;
import com.migration.assistant.dto.QuestionnaireData;
import com.migration.assistant.repository.CitizenRepository;
import com.migration.assistant.repository.RoadmapRuleRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class DomainPersistenceTests {

	@Autowired
	private CitizenRepository citizens;

	@Autowired
	private RoadmapRuleRepository rules;

	@PersistenceContext
	private EntityManager em;

	private final LocalDate today = LocalDate.of(2026, 12, 8);
	private final QuestionnaireData data = new QuestionnaireData(false, 37, null, today, null, null);

	@Test
	void citizenCanBeLoadedBeforeAndAfterFirstQuestionnaireSave() {
		Citizen citizen = reload(citizens.save(new Citizen()));
		assertNull(citizen.getQuestionnaire());
		em.clear();
		citizen.saveQuestionnaire(data);
		Citizen saved = reload(citizens.save(citizen));
		assertEquals(data, saved.getQuestionnaire().getData());
		assertNull(saved.getQuestionnaire().getRoadmap());
	}

	@Test
	void rulesLoadInSourceOrderRegardlessOfInsertionOrder() {
		em.createQuery("delete from RoadmapRule").executeUpdate();
		rules.save(new RoadmapRule("11.3", "Есть ВНЖ", "Подтвердить проживание",
				60, DayType.CALENDAR, "Годовщина выдачи"));
		rules.save(new RoadmapRule("11.1", "Без ВНЖ, более 36 месяцев",
				"Подготовить документы", 30, DayType.CALENDAR, "Возникновение основания"));
		rules.save(new RoadmapRule("11.2", "Без ВНЖ, более 36 месяцев",
				"Подать заявление", 10, DayType.WORKING, "Готовность комплекта"));
		em.flush();
		em.clear();
		assertEquals(List.of("11.1", "11.2", "11.3"),
				rules.findAllByOrderByNumberAsc().stream().map(RoadmapRule::getNumber).toList());
	}

	@Test
	void invalidationPreservesAnotherCitizensRoadmapWithSharedRules() {
		Citizen first = reload(persistCitizenWithRoadmap());
		Citizen second = persistCitizenWithRoadmap();
		first.saveQuestionnaire(new QuestionnaireData(false, 36, null, null, null, null));
		citizens.save(first);
		Citizen loaded = reload(second);
		em.clear();
		var items = loaded.getQuestionnaire().getRoadmap().getItems();
		assertEquals(List.of("11.1", "11.2"), items.stream().map(item -> item.getRule().getNumber()).toList());
		assertEquals(today.plusDays(30), items.getFirst().getDueDate());
		assertCounts(1, 2);
	}

	@Test
	void unchangedSaveKeepsItemsAndChangedSaveDeletesOnlyOwnedRoadmap() {
		Citizen citizen = reload(persistCitizenWithRoadmap());
		citizen.saveQuestionnaire(data);
		citizen = reload(citizens.save(citizen));
		var items = citizen.getQuestionnaire().getRoadmap().getItems();
		assertEquals(List.of(1, 2), items.stream().map(RoadmapItem::getPosition).toList());
		assertEquals("11.1", items.getFirst().getRule().getNumber());
		assertEquals(DayType.WORKING, items.getLast().getRule().getDayType());
		assertEquals("Дата неизвестна", items.getLast().getExplanation());

		var changed = new QuestionnaireData(true, null, null, null, null, today);
		citizen.saveQuestionnaire(changed);
		Questionnaire questionnaire = reload(citizens.save(citizen)).getQuestionnaire();
		assertEquals(changed, questionnaire.getData());
		assertNull(questionnaire.getRoadmap());
		assertCounts(0, 0);
	}

	@Test
	void replacementPersistsOneEmptyRoadmapWithoutOldItems() {
		Citizen citizen = reload(persistCitizenWithRoadmap());
		citizen.getQuestionnaire().replaceRoadmap(new Roadmap(today.plusDays(1)));
		Roadmap current = reload(citizens.save(citizen)).getQuestionnaire().getRoadmap();
		assertEquals(today.plusDays(1), current.getCreationDate());
		assertTrue(current.getItems().isEmpty());
		assertCounts(1, 0);
	}

	@Test
	void deletingCitizenCascadesThroughQuestionnaireButNotRules() {
		em.remove(reload(persistCitizenWithRoadmap()));
		em.flush();
		em.clear();
		assertEquals(0L, em.createQuery("select count(q) from Questionnaire q", Long.class).getSingleResult());
		assertCounts(0, 0);
	}

	private Citizen persistCitizenWithRoadmap() {
		var applicableRules = rules.findAllByOrderByNumberAsc().stream().filter(rule -> rule.matches(data)).toList();
		Roadmap roadmap = new Roadmap(today);
		roadmap.addItem(applicableRules.getFirst(), new DeadlineResult(today, today.plusDays(30), null), null);
		String reason = "Дата неизвестна";
		roadmap.addItem(applicableRules.getLast(), new DeadlineResult(null, null, reason), reason);
		Citizen citizen = new Citizen();
		citizen.saveQuestionnaire(data);
		citizen.getQuestionnaire().replaceRoadmap(roadmap);
		return citizens.save(citizen);
	}

	private Citizen reload(Citizen citizen) {
		em.flush();
		em.clear();
		return citizens.findById(citizen.getId()).orElseThrow();
	}

	private void assertCounts(long roadmaps, long items) {
		assertEquals(roadmaps, em.createQuery("select count(r) from Roadmap r", Long.class).getSingleResult());
		assertEquals(items, ((Number) em.createNativeQuery("select count(*) from roadmap_item")
				.getSingleResult()).longValue());
		assertEquals(3L, em.createQuery("select count(r) from RoadmapRule r", Long.class).getSingleResult());
	}
}
