package com.migration.assistant.model;

import java.util.Objects;

import com.migration.assistant.dto.QuestionnaireData;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;

@Entity
public class RoadmapRule {

	@Id
	@Column(name = "rule_number")
	private String number;

	@Column(name = "rule_condition", nullable = false)
	private String condition;

	@Column(name = "rule_action", nullable = false)
	private String action;

	@Column(nullable = false)
	private Integer days;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private DayType dayType;

	@Column(nullable = false)
	private String referenceEvent;

	protected RoadmapRule() {
	}

	public RoadmapRule(String number, String condition, String action, Integer days,
			DayType dayType, String referenceEvent) {
		this.number = Objects.requireNonNull(number);
		this.condition = Objects.requireNonNull(condition);
		this.action = Objects.requireNonNull(action);
		this.days = Objects.requireNonNull(days);
		this.dayType = Objects.requireNonNull(dayType);
		this.referenceEvent = Objects.requireNonNull(referenceEvent);
	}

	public boolean matches(QuestionnaireData data) {
		return switch (number) {
			case "11.1", "11.2" -> Boolean.FALSE.equals(data.hasPermit())
					&& data.residenceMonths() != null && data.residenceMonths() > 36;
			case "11.3" -> Boolean.TRUE.equals(data.hasPermit());
			default -> throw new IllegalStateException("Неизвестное правило: " + number);
		};
	}

	public String getNumber() {
		return number;
	}

	public String getCondition() {
		return condition;
	}

	public String getAction() {
		return action;
	}

	public Integer getDays() {
		return days;
	}

	public DayType getDayType() {
		return dayType;
	}

	public String getReferenceEvent() {
		return referenceEvent;
	}
}
