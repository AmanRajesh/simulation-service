package com.IDP.simulation_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

@Configuration
public class AppConfig {

    @Bean
    public ObjectMapper objectMapper() {
        // A pure Jackson 3 ObjectMapper. No extra modules needed!
        return new ObjectMapper();
    }
}