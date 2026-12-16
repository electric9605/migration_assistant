package com.migration.assistant.repository;

import java.util.Optional;

import com.migration.assistant.model.Citizen;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

public interface CitizenRepository extends Repository<Citizen, Long> {

	Citizen save(Citizen citizen);

	@EntityGraph(attributePaths = "questionnaire.roadmap.items.rule")
	Optional<Citizen> findById(Long id);
}
