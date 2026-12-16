package com.migration.assistant.controller;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.migration.assistant.dto.QuestionnaireData;
import com.migration.assistant.dto.RoadmapResponse;
import com.migration.assistant.dto.SaveResult;
import com.migration.assistant.model.Citizen;
import com.migration.assistant.model.Questionnaire;
import com.migration.assistant.repository.CitizenRepository;
import com.migration.assistant.service.QuestionnaireValidator;
import com.migration.assistant.service.RoadmapBuilder;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.WebUtils;

@RestController
@RequestMapping("/api")
public class MigrationController {

	private static final String CITIZEN_ID = "citizenId";

	private final CitizenRepository citizens;
	private final QuestionnaireValidator validator;
	private final RoadmapBuilder builder;
	private final TransactionTemplate transactions;

	public MigrationController(CitizenRepository citizens, QuestionnaireValidator validator,
			RoadmapBuilder builder, TransactionTemplate transactions) {
		this.citizens = citizens;
		this.validator = validator;
		this.builder = builder;
		this.transactions = transactions;
	}

	@GetMapping("/questionnaire")
	@Transactional(readOnly = true)
	public ResponseEntity<QuestionnaireData> getQuestionnaire(HttpSession session) {
		return currentCitizen(session).map(Citizen::getQuestionnaire)
				.map(Questionnaire::getData)
				.map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.noContent().build());
	}

	@PutMapping("/questionnaire")
	public ResponseEntity<SaveResult> saveQuestionnaire(@RequestBody QuestionnaireData data, HttpSession session) {
		var result = validator.validateAndNormalize(data);
		if (!result.errors().isEmpty()) {
			return ResponseEntity.badRequest().body(new SaveResult(false, result.errors()));
		}

		// Одновременные первые сохранения в одной сессии должны создать одного гражданина.
		synchronized (WebUtils.getSessionMutex(session)) {
			Long id = transactions.execute(status -> {
				Citizen citizen = currentCitizen(session).orElseGet(Citizen::new);
				citizen.saveQuestionnaire(result.normalizedData());
				return citizens.save(citizen).getId();
			});
			session.setAttribute(CITIZEN_ID, id);
		}
		return ResponseEntity.ok(new SaveResult(true, List.of()));
	}

	@PostMapping("/roadmap")
	public ResponseEntity<?> generateRoadmap(HttpSession session) {
		synchronized (WebUtils.getSessionMutex(session)) {
			return transactions.execute(status -> {
				var questionnaire = currentCitizen(session).map(Citizen::getQuestionnaire);
				if (questionnaire.isEmpty()) {
					return ResponseEntity.status(HttpStatus.CONFLICT)
							.body(Map.of("errors", List.of("Сначала сохраните анкету.")));
				}
				Questionnaire saved = questionnaire.get();
				var roadmap = builder.build(saved.getData());
				saved.replaceRoadmap(roadmap);
				return ResponseEntity.ok(RoadmapResponse.from(roadmap));
			});
		}
	}

	private Optional<Citizen> currentCitizen(HttpSession session) {
		return Optional.ofNullable((Long) session.getAttribute(CITIZEN_ID)).flatMap(citizens::findById);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<SaveResult> invalidRequest() {
		return ResponseEntity.badRequest().body(new SaveResult(false, List.of(
				"Проверьте синтаксис JSON, типы полей и даты. Формат даты — ГГГГ-ММ-ДД.")));
	}
}
