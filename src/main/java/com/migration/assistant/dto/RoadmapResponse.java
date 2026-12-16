package com.migration.assistant.dto;

import java.time.LocalDate;
import java.util.List;

import com.migration.assistant.model.DayType;
import com.migration.assistant.model.Roadmap;
import com.migration.assistant.model.RoadmapItem;

public record RoadmapResponse(LocalDate creationDate, List<Item> items, String message) {

	public static RoadmapResponse from(Roadmap roadmap) {
		var items = roadmap.getItems().stream().map(Item::from).toList();
		String message = items.isEmpty() ? "По разделу 11 подходящих действий нет." : null;
		return new RoadmapResponse(roadmap.getCreationDate(), items, message);
	}

	public record Item(int position, String number, String action, int days, DayType dayType,
			String referenceEvent, LocalDate referenceDate, LocalDate dueDate, String explanation) {

		private static Item from(RoadmapItem item) {
			var rule = item.getRule();
			return new Item(item.getPosition(), rule.getNumber(), rule.getAction(), rule.getDays(),
					rule.getDayType(), rule.getReferenceEvent(), item.getReferenceDate(),
					item.getDueDate(), item.getExplanation());
		}
	}
}
