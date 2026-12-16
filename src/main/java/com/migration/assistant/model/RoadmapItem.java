package com.migration.assistant.model;

import java.time.LocalDate;
import java.util.Objects;

import com.migration.assistant.dto.DeadlineResult;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

@Embeddable
public class RoadmapItem {

	@Column(name = "item_position", nullable = false)
	private Integer position;
	private LocalDate referenceDate;
	private LocalDate dueDate;
	private String explanation;

	@ManyToOne(optional = false)
	@JoinColumn(name = "rule_number", nullable = false)
	private RoadmapRule rule;

	protected RoadmapItem() {
	}

	public RoadmapItem(Integer position, RoadmapRule rule, DeadlineResult dates, String explanation) {
		if (position == null || position < 1) {
			throw new IllegalArgumentException("Позиция пункта должна быть положительной");
		}
		if (!Objects.equals(dates.explanation(), explanation)) {
			throw new IllegalArgumentException("Пояснение должно соответствовать результату расчёта");
		}
		this.position = position;
		this.rule = Objects.requireNonNull(rule);
		this.referenceDate = dates.referenceDate();
		this.dueDate = dates.dueDate();
		this.explanation = explanation;
	}

	public Integer getPosition() {
		return position;
	}

	public RoadmapRule getRule() {
		return rule;
	}

	public LocalDate getReferenceDate() {
		return referenceDate;
	}

	public LocalDate getDueDate() {
		return dueDate;
	}

	public String getExplanation() {
		return explanation;
	}
}
