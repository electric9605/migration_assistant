package com.migration.assistant.service;

import java.util.List;

import com.migration.assistant.model.DayType;
import com.migration.assistant.model.RoadmapRule;
import com.migration.assistant.repository.RoadmapRuleRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class RuleCatalog {

	private static final String APPLICATION = "ВНЖ нет, срок проживания более 36 месяцев";
	private static final List<String> NUMBERS = List.of("11.1", "11.2", "11.3");

	private final RoadmapRuleRepository repository;

	public RuleCatalog(RoadmapRuleRepository repository) {
		this.repository = repository;
	}

	public List<RoadmapRule> getRules() {
		return repository.findAllByOrderByNumberAsc().stream()
				.filter(rule -> NUMBERS.contains(rule.getNumber()))
				.toList();
	}

	@Transactional
	public void initialize() {
		var existing = getRules().stream().map(RoadmapRule::getNumber).toList();
		var defaults = List.of(
				new RoadmapRule("11.1", APPLICATION,
						"Определить основание обращения, подготовить документы о доходе, месте проживания, "
								+ "выполнении медицинских и языковых требований.",
						30, DayType.CALENDAR, "Возникновение основания обращения"),
				new RoadmapRule("11.2", APPLICATION,
						"Подать заявление и комплект документов в МВД. После положительного решения получить ВНЖ. "
								+ "Срок относится к подаче заявления, а не к решению МВД.",
						10, DayType.WORKING, "Подготовка комплекта документов"),
				new RoadmapRule("11.3", "ВНЖ имеется",
						"Направить ежегодное уведомление о подтверждении проживания "
								+ "с актуальными сведениями об адресе и доходе.",
						60, DayType.CALENDAR, "Каждая годовщина выдачи ВНЖ"));
		for (RoadmapRule rule : defaults) {
			if (!existing.contains(rule.getNumber())) {
				repository.save(rule);
			}
		}
	}
}
