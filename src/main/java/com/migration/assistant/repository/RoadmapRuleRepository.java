package com.migration.assistant.repository;

import java.util.List;

import com.migration.assistant.model.RoadmapRule;
import org.springframework.data.repository.Repository;

public interface RoadmapRuleRepository extends Repository<RoadmapRule, String> {

	RoadmapRule save(RoadmapRule rule);

	List<RoadmapRule> findAllByOrderByNumberAsc();
}
