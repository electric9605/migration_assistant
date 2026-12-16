package com.migration.assistant.service;

import java.time.Clock;
import java.time.LocalDate;

import com.migration.assistant.dto.DeadlineResult;
import com.migration.assistant.dto.QuestionnaireData;
import com.migration.assistant.model.Roadmap;
import com.migration.assistant.model.RoadmapRule;
import org.springframework.stereotype.Component;

@Component
public class RoadmapBuilder {

	private final RuleCatalog ruleCatalog;
	private final DeadlineCalculator deadlineCalculator;
	private final Clock clock;

	public RoadmapBuilder(RuleCatalog ruleCatalog, DeadlineCalculator deadlineCalculator, Clock clock) {
		this.ruleCatalog = ruleCatalog;
		this.deadlineCalculator = deadlineCalculator;
		this.clock = clock;
	}

	public Roadmap build(QuestionnaireData data) {
		var rules = ruleCatalog.getRules();
		Roadmap roadmap = new Roadmap(LocalDate.now(clock));
		for (RoadmapRule rule : rules) {
			if (rule.matches(data)) {
				DeadlineResult dates = deadlineCalculator.calculate(rule, data);
				roadmap.addItem(rule, dates, dates.explanation());
			}
		}
		return roadmap;
	}
}
