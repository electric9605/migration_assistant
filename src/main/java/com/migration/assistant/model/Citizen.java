package com.migration.assistant.model;

import com.migration.assistant.dto.QuestionnaireData;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;

@Entity
public class Citizen {

	@Id
	@GeneratedValue
	private Long id;

	@OneToOne(cascade = CascadeType.ALL, orphanRemoval = true)
	private Questionnaire questionnaire;

	public Long getId() {
		return id;
	}

	public Questionnaire getQuestionnaire() {
		return questionnaire;
	}

	public void saveQuestionnaire(QuestionnaireData data) {
		if (questionnaire == null) {
			attachQuestionnaire(new Questionnaire(data));
		} else {
			questionnaire.updateIfChanged(data);
		}
	}

	private void attachQuestionnaire(Questionnaire questionnaire) {
		this.questionnaire = questionnaire;
	}
}
