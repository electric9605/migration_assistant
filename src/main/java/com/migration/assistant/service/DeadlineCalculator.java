package com.migration.assistant.service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;

import com.migration.assistant.dto.DeadlineResult;
import com.migration.assistant.dto.QuestionnaireData;
import com.migration.assistant.model.RoadmapRule;
import org.springframework.stereotype.Component;

@Component
public class DeadlineCalculator {

	private final Clock clock;

	public DeadlineCalculator(Clock clock) {
		this.clock = clock;
	}

	public DeadlineResult calculate(RoadmapRule rule, QuestionnaireData data) {
		LocalDate today = LocalDate.now(clock);
		LocalDate reference = switch (rule.getNumber()) {
			case "11.1" -> data.groundDate();
			case "11.2" -> data.documentsReadyDate();
			case "11.3" -> data.permitIssueDate() == null ? null
					: nextAnniversary(data.permitIssueDate(), today, rule.getDays());
			default -> throw new IllegalArgumentException("Неизвестное правило: " + rule.getNumber());
		};
		if (reference == null) {
			String reason = switch (rule.getNumber()) {
				case "11.1" -> "Не указана дата возникновения основания обращения.";
				case "11.2" -> "Не указана дата готовности комплекта документов.";
				default -> "Не указана дата выдачи ВНЖ.";
			};
			return new DeadlineResult(null, null, reason);
		}
		LocalDate due = switch (rule.getDayType()) {
			case CALENDAR -> reference.plusDays(rule.getDays());
			case WORKING -> addWorkingDays(reference, rule.getDays());
		};
		return new DeadlineResult(reference, due, due.isBefore(today) ? "Срок истёк" : null);
	}

	private LocalDate nextAnniversary(LocalDate issued, LocalDate today, int days) {
		// Годовщина может быть в прошлом году, если её срок ещё не истёк.
		LocalDate earliest = today.minusDays(days);
		int year = Math.max(issued.getYear() + 1, earliest.getYear());
		LocalDate anniversary = issued.withYear(year);
		return anniversary.isBefore(earliest) ? issued.withYear(year + 1) : anniversary;
	}

	private LocalDate addWorkingDays(LocalDate reference, int remaining) {
		LocalDate date = reference;
		while (remaining > 0) {
			date = date.plusDays(1);
			if (date.getDayOfWeek() != DayOfWeek.SATURDAY && date.getDayOfWeek() != DayOfWeek.SUNDAY) {
				remaining--;
			}
		}
		return date;
	}
}
