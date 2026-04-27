package com.IDP.simulation_service.messaging;

import com.IDP.simulation_service.dto.RoutePoint;
import com.IDP.simulation_service.service.DemonstrationEngine;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SimulationEventListener {

    private final ObjectMapper objectMapper;
    private final DemonstrationEngine demonstrationEngine;

    public SimulationEventListener(ObjectMapper objectMapper, DemonstrationEngine demonstrationEngine) {
        this.objectMapper = objectMapper;
        this.demonstrationEngine = demonstrationEngine;
    }

    @KafkaListener(topics = "journey-events", groupId = "simulation-group")
    public void consumeJourneyEvent(String message) {
        try {
            JsonNode payload = objectMapper.readTree(message);
            String eventType = payload.get("eventType").asText();
            String sessionId = payload.get("sessionId").asText();

            if ("JOURNEY_STARTED".equals(eventType)) {
                String vehicleType = payload.get("vehicleType").asText();
                JsonNode routeNode = payload.get("route");

                List<RoutePoint> route = objectMapper.convertValue(
                        routeNode,
                        new TypeReference<List<RoutePoint>>() {}
                );

                // Hand the data off to the async demonstration engine
                demonstrationEngine.startFleetSimulation(sessionId, vehicleType, route);

            } else if ("JOURNEY_ENDED".equals(eventType)) {
                // Kill the Flux stream immediately
                demonstrationEngine.stopSimulation(sessionId);
            }

        } catch (Exception e) {
            System.err.println("❌ Error processing simulation event: " + e.getMessage());
        }
    }
}
