package com.drishva.engine;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Drishva intelligence engine.
 *
 * <p>Modular monolith. Modules (packages) talk through service interfaces, never reaching into each
 * other's tables, so any module can later be extracted into its own service. See docs/ARCHITECTURE.md.
 */
@SpringBootApplication
@EnableScheduling
public class EngineApplication {

	public static void main(String[] args) {
		SpringApplication.run(EngineApplication.class, args);
	}

}
