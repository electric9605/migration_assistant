package com.migration.assistant;

import java.time.Clock;

import com.migration.assistant.service.RuleCatalog;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.cfg.CoercionAction;
import tools.jackson.databind.cfg.CoercionInputShape;

@SpringBootApplication
public class MigrationAssistantApplication {

	public static void main(String[] args) {
		SpringApplication.run(MigrationAssistantApplication.class, args);
	}

	@Bean
	Clock clock() {
		return Clock.systemDefaultZone();
	}

	@Bean
	SmartInitializingSingleton initializeRules(RuleCatalog catalog) {
		// Заполнить справочник через транзакционный прокси до приёма HTTP-запросов.
		return catalog::initialize;
	}

	@Bean
	JsonMapperBuilderCustomizer strictStringFields() {
		return builder -> builder.withCoercionConfig(String.class, config -> config
				.setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
				.setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
				.setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail));
	}

}
