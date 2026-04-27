package com.IDP.simulation_service.dto;

public record LocationPing(
        String sessionId,
        String vehicleType,
        double latitude,
        double longitude,
        double bearing,
        double speed,
        String status
) {}
