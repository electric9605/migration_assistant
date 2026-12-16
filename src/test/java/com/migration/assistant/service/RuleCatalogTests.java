package com.migration.assistant.service;

import java.util.List;

import com.migration.assistant.dto.QuestionnaireData;
import com.migration.assistant.model.DayType;
import com.migration.assistant.model.RoadmapRule;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class RuleCatalogTests {

	@Autowired
	private RuleCatalog catalog;

	@PersistenceContext
	private EntityManager em;

	@Test
	void startupProvidesOrderedRulesWithCorrectTerms() {
		var rules = catalog.getRules();
		assertEquals(List.of("11.1", "11.2", "11.3"), rules.stream().map(RoadmapRule::getNumber).toList());
		assertEquals(List.of(30, 10, 60), rules.stream().map(RoadmapRule::getDays).toList());
		assertEquals(List.of(DayType.CALENDAR, DayType.WORKING, DayType.CALENDAR),
				rules.stream().map(RoadmapRule::getDayType).toList());
	}

	@Test
	void repeatedInitializationOnlyFillsMissingRules() {
		em.createQuery("delete from RoadmapRule where number = '11.2'").executeUpdate();
		em.createQuery("update RoadmapRule set action = 'Сохранённое описание' where number = '11.1'")
				.executeUpdate();
		catalog.initialize();
		em.flush();
		em.clear();
		catalog.initialize();
		em.flush();
		em.clear();
		var rules = catalog.getRules();
		assertEquals(List.of("11.1", "11.2", "11.3"), rules.stream().map(RoadmapRule::getNumber).toList());
		assertEquals("Сохранённое описание", rules.getFirst().getAction());
	}

	@Test
	void catalogMatchesPermitAndResidenceThreshold() {
		assertEquals(List.of(), matching(false, 36));
		assertEquals(List.of("11.1", "11.2"), matching(false, 37));
		assertEquals(List.of("11.3"), matching(true, null));
	}

	private List<String> matching(boolean permit, Integer months) {
		var data = new QuestionnaireData(permit, months, null, null, null, null);
		return catalog.getRules().stream().filter(rule -> rule.matches(data)).map(RoadmapRule::getNumber).toList();
	}
}
