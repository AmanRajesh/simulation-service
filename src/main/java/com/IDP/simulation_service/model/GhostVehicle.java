package com.IDP.simulation_service.model;

import com.IDP.simulation_service.dto.LocationPing;
import com.IDP.simulation_service.dto.RoutePoint;
import com.IDP.simulation_service.util.GeoUtils;

public class GhostVehicle {
    private final String sessionId;
    private final String status;
    private final double speedMetersPerSecond;
    private double currentHeading;
    private RoutePoint currentLocation;

    public GhostVehicle(String sessionId, String status, RoutePoint startLocation, double speedKmh, double heading) {
        this.sessionId = sessionId;
        this.status = status;
        this.currentLocation = startLocation;
        this.speedMetersPerSecond = speedKmh / 3.6; // Convert KM/H to M/S
        this.currentHeading = heading;
    }

    // Moves the vehicle forward based on elapsed time
    public void move(double secondsElapsed) {
        double distanceToMove = speedMetersPerSecond * secondsElapsed;
        this.currentLocation = GeoUtils.calculateDestination(currentLocation, distanceToMove, currentHeading);
    }

    public RoutePoint getCurrentLocation() {
        return currentLocation;
    }

    public LocationPing toLocationPing(String vehicleType) {
        return new LocationPing(
                sessionId,
                vehicleType,
                currentLocation.latitude(),
                currentLocation.longitude(),
                currentHeading,
                speedMetersPerSecond * 3.6, // Convert back to KM/H for UI
                status
        );
    }
}