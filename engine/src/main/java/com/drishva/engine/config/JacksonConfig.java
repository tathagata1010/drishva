package com.drishva.engine.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Provides a shared {@link ObjectMapper} bean for injection.
 *
 * <p>Spring Boot 4's MVC layer uses an internal mapper and does not publish one for autowiring, so
 * we expose a single application-wide instance (used by ingestion JSON parsing and token handling).
 */
@Configuration
public class JacksonConfig {

    @Bean
    @ConditionalOnMissingBean
    ObjectMapper objectMapper() {
        return JsonMapper.builder().findAndAddModules().build();
    }
}
