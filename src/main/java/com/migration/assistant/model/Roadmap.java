package com.migration.assistant.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.migration.assistant.dto.DeadlineResult;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.UniqueConstraint;

@Entity
public class Roadmap {

	@Id
	@GeneratedValue
	private Long id;

	@Column(nullable = false)
	private LocalDate creationDate;

	@ElementCollection
	@CollectionTable(name = "roadmap_item", joinColumns = @JoinColumn(name = "roadmap_id", nullable = false),
			uniqueConstraints = @UniqueConstraint(columnNames = {"roadmap_id", "item_position"}))
	@OrderBy("position ASC")
	private List<RoadmapItem> items = new ArrayList<>();

	protected Roadmap() {
	}

	public Roadmap(LocalDate currentDate) {
		creationDate = Objects.requireNonNull(currentDate);
	}

	public LocalDate getCreationDate() {
		return creationDate;
	}

	public List<RoadmapItem> getItems() {
		return List.copyOf(items);
	}

	public void addItem(RoadmapRule rule, DeadlineResult dates, String explanation) {
		items.add(new RoadmapItem(items.size() + 1, rule, dates, explanation));
	}

	public void clearItems() {
		items.clear();
	}
}
