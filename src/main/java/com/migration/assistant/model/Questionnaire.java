package com.migration.assistant.model;

import java.time.LocalDate;
import java.util.Objects;

import com.migration.assistant.dto.QuestionnaireData;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import org.hibernate.Length;

@Entity
public class Questionnaire {

	@Id
	@GeneratedValue
	private Long id;

	@Column(nullable = false)
	private Boolean hasPermit;
	private Integer residenceMonths;
	@Column(length = Length.LONG32)
	private String applicationGround;
	private LocalDate groundDate;
	private LocalDate documentsReadyDate;
	private LocalDate permitIssueDate;

	@OneToOne(cascade = CascadeType.ALL, orphanRemoval = true)
	private Roadmap roadmap;

	protected Questionnaire() {
	}

	public Questionnaire(QuestionnaireData data) {
		applyData(data);
	}

	public QuestionnaireData getData() {
		return new QuestionnaireData(hasPermit, residenceMonths, applicationGround,
				groundDate, documentsReadyDate, permitIssueDate);
	}

	public Roadmap getRoadmap() {
		return roadmap;
	}

	/** Сравниваются данные после проверки и нормализации (SD-02). */
	public void updateIfChanged(QuestionnaireData data) {
		if (!getData().equals(data)) {
			applyData(data);
			removeOldRoadmapAndItems();
		}
	}

	private void applyData(QuestionnaireData data) {
		if (data.hasPermit() == null || (!data.hasPermit()
				&& (data.residenceMonths() == null || data.residenceMonths() < 0))) {
			throw new IllegalArgumentException("Не указано наличие ВНЖ или некорректен срок проживания");
		}
		hasPermit = data.hasPermit();
		residenceMonths = data.residenceMonths();
		applicationGround = data.applicationGround();
		groundDate = data.groundDate();
		documentsReadyDate = data.documentsReadyDate();
		permitIssueDate = data.permitIssueDate();
	}

	public void replaceRoadmap(Roadmap newRoadmap) {
		Objects.requireNonNull(newRoadmap);
		if (roadmap != newRoadmap) {
			removeOldRoadmapAndItems();
			attachRoadmap(newRoadmap);
		}
	}

	private void removeOldRoadmapAndItems() {
		if (roadmap != null) {
			roadmap.clearItems();
			detachRoadmap();
		}
	}

	private void detachRoadmap() {
		roadmap = null;
	}

	private void attachRoadmap(Roadmap newRoadmap) {
		roadmap = newRoadmap;
	}
}
