package com.migration.assistant.controller;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

import com.migration.assistant.repository.CitizenRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:migration-api-test")
@AutoConfigureMockMvc
class MigrationControllerTests {

	private static final String APPLICATION = """
			{"hasPermit":false,"residenceMonths":37,"groundDate":"2026-12-08","documentsReadyDate":"2026-12-18"}
			""";
	private static final String PERMIT = """
			{"hasPermit":true,"permitIssueDate":"2025-12-15"}
			""";

	@TestBean
	private Clock clock;

	static Clock clock() {
		return Clock.fixed(LocalDate.of(2026, 12, 16).atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
	}

	@Autowired
	private MockMvc mvc;

	@Autowired
	private CitizenRepository citizens;

	@Autowired
	private JdbcTemplate jdbc;

	private final MockHttpSession session = new MockHttpSession();

	@Test
	void emptySessionDoesNotCreateCitizen() throws Exception {
		Long before = jdbc.queryForObject("select count(*) from citizen", Long.class);
		read(session).andExpect(status().isNoContent()).andExpect(content().string(""));
		generate(session).andExpect(status().isConflict())
				.andExpect(jsonPath("$.errors[0]").value("Сначала сохраните анкету."));
		save(session, "{}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.saved").value(false));
		assertNull(session.getAttribute("citizenId"));
		assertEquals(before, jdbc.queryForObject("select count(*) from citizen", Long.class));
	}

	@Test
	void saveNormalizesAndReadReturnsOnlyQuestionnaireWithoutGeneratingMap() throws Exception {
		save(session, """
				{"hasPermit":true,"residenceMonths":37,"permitIssueDate":"2025-12-15","applicationGround":"Работа"}
				""").andExpect(status().isOk()).andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
				.andExpect(jsonPath("$.saved").value(true)).andExpect(jsonPath("$.errors").isEmpty());
		Long id = assertInstanceOf(Long.class, session.getAttribute("citizenId"));
		read(session).andExpect(status().isOk()).andExpect(jsonPath("$.hasPermit").value(true))
				.andExpect(jsonPath("$.permitIssueDate").value("2025-12-15"))
				.andExpect(jsonPath("$.residenceMonths").doesNotExist())
				.andExpect(jsonPath("$.applicationGround").doesNotExist())
				.andExpect(jsonPath("$.id").doesNotHaveJsonPath());
		assertNull(citizens.findById(id).orElseThrow().getQuestionnaire().getRoadmap());
	}

	@Test
	void longGroundSurvivesPersistenceWithoutTruncation() throws Exception {
		String ground = "Основание ".repeat(30) + "обращения";
		save(session, """
				{"hasPermit":false,"residenceMonths":37,"applicationGround":"%s"}
				""".formatted(ground)).andExpect(status().isOk());
		read(session).andExpect(status().isOk()).andExpect(jsonPath("$.applicationGround").value(ground));
	}

	@Test
	void applicationReturnsOrderedActionsAndReplacesPreviousMap() throws Exception {
		save(session, APPLICATION).andExpect(status().isOk());
		generate(session).andExpect(status().isOk()).andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
				.andExpect(jsonPath("$.creationDate").value("2026-12-16"))
				.andExpect(jsonPath("$.items.length()").value(2))
				.andExpect(jsonPath("$.items[0].number").value("11.1"))
				.andExpect(jsonPath("$.items[0].position").value(1))
				.andExpect(jsonPath("$.items[0].action").isNotEmpty())
				.andExpect(jsonPath("$.items[0].referenceDate").value("2026-12-08"))
				.andExpect(jsonPath("$.items[0].dueDate").value("2027-01-07"))
				.andExpect(jsonPath("$.items[1].number").value("11.2"))
				.andExpect(jsonPath("$.items[1].dueDate").value("2027-01-01"))
				.andExpect(jsonPath("$.items[0].rule").doesNotHaveJsonPath())
				.andExpect(jsonPath("$.id").doesNotHaveJsonPath());
		Long old = roadmapId(session);
		assertNotNull(old);
		generate(session).andExpect(status().isOk());
		assertNotEquals(old, roadmapId(session));
		assertDeleted(old);
		assertEquals(2, citizens.findById((Long) session.getAttribute("citizenId")).orElseThrow()
				.getQuestionnaire().getRoadmap().getItems().size());
	}

	@Test
	void thirtySixMonthsProducesStoredEmptyMapWithMessage() throws Exception {
		save(session, "{\"hasPermit\":false,\"residenceMonths\":36}").andExpect(status().isOk());
		generate(session).andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty())
				.andExpect(jsonPath("$.message").value("По разделу 11 подходящих действий нет."));
		assertNotNull(roadmapId(session));
	}

	@Test
	void missingDatesKeepRelativeTermsAndReasons() throws Exception {
		save(session, "{\"hasPermit\":false,\"residenceMonths\":37}").andExpect(status().isOk());
		generate(session).andExpect(status().isOk())
				.andExpect(jsonPath("$.items[0].days").value(30))
				.andExpect(jsonPath("$.items[0].dayType").value("CALENDAR"))
				.andExpect(jsonPath("$.items[0].dueDate").doesNotExist())
				.andExpect(jsonPath("$.items[0].explanation").isNotEmpty())
				.andExpect(jsonPath("$.items[1].days").value(10))
				.andExpect(jsonPath("$.items[1].dayType").value("WORKING"))
				.andExpect(jsonPath("$.items[1].referenceEvent").isNotEmpty())
				.andExpect(jsonPath("$.items[1].explanation").isNotEmpty());
	}

	@Test
	void invalidUpdateAndReadPreserveExistingDataAndMap() throws Exception {
		save(session, APPLICATION).andExpect(status().isOk());
		generate(session).andExpect(status().isOk());
		Long old = roadmapId(session);
		save(session, "{\"residenceMonths\":-1}").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.saved").value(false))
				.andExpect(jsonPath("$.errors.length()").value(2))
				.andExpect(jsonPath("$.errors[0]").value("Укажите, есть ли у вас ВНЖ."));
		read(session).andExpect(status().isOk()).andExpect(jsonPath("$.residenceMonths").value(37));
		assertEquals(old, roadmapId(session));
	}

	@Test
	void onlyChangesToNormalizedDataInvalidateMap() throws Exception {
		save(session, PERMIT).andExpect(status().isOk());
		generate(session).andExpect(status().isOk());
		Object id = session.getAttribute("citizenId");
		Long old = roadmapId(session);
		save(session, """
				{"hasPermit":true,"permitIssueDate":"2025-12-15","residenceMonths":37}
				""").andExpect(status().isOk());
		assertEquals(old, roadmapId(session));
		save(session, APPLICATION).andExpect(status().isOk());
		assertEquals(id, session.getAttribute("citizenId"));
		assertNull(roadmapId(session));
		assertDeleted(old);
	}

	@Test
	void independentSessionsKeepSeparateAnswersAndMaps() throws Exception {
		var other = new MockHttpSession();
		save(session, PERMIT).andExpect(status().isOk());
		read(other).andExpect(status().isNoContent());
		save(other, APPLICATION).andExpect(status().isOk());
		assertNotEquals(session.getAttribute("citizenId"), other.getAttribute("citizenId"));
		generate(session).andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(1))
				.andExpect(jsonPath("$.items[0].number").value("11.3"))
				.andExpect(jsonPath("$.items[0].referenceDate").value("2026-12-15"))
				.andExpect(jsonPath("$.items[0].dueDate").value("2027-02-13"));
		Long old = roadmapId(session);
		generate(other).andExpect(status().isOk()).andExpect(jsonPath("$.items.length()").value(2));
		save(other, "{\"hasPermit\":true}").andExpect(status().isOk());
		assertNull(roadmapId(other));
		read(session).andExpect(jsonPath("$.permitIssueDate").value("2025-12-15"));
		assertEquals(old, roadmapId(session));
	}

	@ParameterizedTest
	@ValueSource(strings = {"{", "{\"hasPermit\":true,\"permitIssueDate\":\"2025-02-29\"}",
			"{\"hasPermit\":true,\"permitIssueDate\":\"15.12.2025\"}",
			"{\"hasPermit\":false,\"residenceMonths\":36.5}", "{\"hasPermit\":1}",
			"{\"hasPermit\":false,\"residenceMonths\":2147483648}",
			"{\"hasPermit\":false,\"residenceMonths\":37,\"applicationGround\":false}",
			"{\"hasPermit\":false,\"residenceMonths\":37,\"applicationGround\":123}",
			"{\"hasPermit\":false,\"residenceMonths\":37,\"applicationGround\":1.5}"})
	void malformedInputReturnsSafeErrorAndDoesNotOverwriteAnswers(String body) throws Exception {
		save(session, PERMIT).andExpect(status().isOk());
		save(session, body).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.saved").value(false)).andExpect(jsonPath("$.errors[0]").isNotEmpty())
				.andExpect(jsonPath("$.trace").doesNotHaveJsonPath());
		read(session).andExpect(jsonPath("$.permitIssueDate").value("2025-12-15"));
	}

	private ResultActions read(MockHttpSession user) throws Exception {
		return mvc.perform(get("/api/questionnaire").session(user));
	}

	private ResultActions save(MockHttpSession user, String body) throws Exception {
		return mvc.perform(put("/api/questionnaire").session(user).contentType(APPLICATION_JSON).content(body));
	}

	private ResultActions generate(MockHttpSession user) throws Exception {
		return mvc.perform(post("/api/roadmap").session(user));
	}

	private Long roadmapId(MockHttpSession user) {
		return jdbc.queryForObject("""
				select q.roadmap_id from citizen c join questionnaire q on q.id = c.questionnaire_id
				where c.id = ?
				""", Long.class, user.getAttribute("citizenId"));
	}

	private void assertDeleted(Long id) {
		assertEquals(0, jdbc.queryForObject("select count(*) from roadmap where id = ?", Integer.class, id));
		assertEquals(0, jdbc.queryForObject("select count(*) from roadmap_item where roadmap_id = ?", Integer.class, id));
		assertEquals(3, jdbc.queryForObject("select count(*) from roadmap_rule", Integer.class));
	}
}
