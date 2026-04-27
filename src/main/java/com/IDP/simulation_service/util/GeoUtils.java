package com.IDP.simulation_service.util;

import com.IDP.simulation_service.dto.RoutePoint;

public class GeoUtils {
    private static final double EARTH_RADIUS_METERS = 6371000.0;

    // Calculates distance between two coordinates in meters
    public static double calculateDistance(RoutePoint p1, RoutePoint p2) {
        double dLat = Math.toRadians(p2.latitude() - p1.latitude());
        double dLon = Math.toRadians(p2.longitude() - p1.longitude());
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(p1.latitude())) * Math.cos(Math.toRadians(p2.latitude())) *
                        Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return EARTH_RADIUS_METERS * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    // Calculates the bearing (heading) from point 1 to point 2 in degrees
    public static double calculateBearing(RoutePoint p1, RoutePoint p2) {
        double lat1 = Math.toRadians(p1.latitude());
        double lat2 = Math.toRadians(p2.latitude());
        double dLon = Math.toRadians(p2.longitude() - p1.longitude());

        double y = Math.sin(dLon) * Math.cos(lat2);
        double x = Math.cos(lat1) * Math.sin(lat2) - Math.sin(lat1) * Math.cos(lat2) * Math.cos(dLon);
        double bearing = Math.toDegrees(Math.atan2(y, x));
        return (bearing + 360) % 360;
    }

    // Calculates a new coordinate given a starting point, distance (meters), and bearing (degrees)
    public static RoutePoint calculateDestination(RoutePoint start, double distanceMeters, double bearingDegrees) {
        double lat1 = Math.toRadians(start.latitude());
        double lon1 = Math.toRadians(start.longitude());
        double brng = Math.toRadians(bearingDegrees);
        double dR = distanceMeters / EARTH_RADIUS_METERS;

        double lat2 = Math.asin(Math.sin(lat1) * Math.cos(dR) +
                Math.cos(lat1) * Math.sin(dR) * Math.cos(brng));
        double lon2 = lon1 + Math.atan2(Math.sin(brng) * Math.sin(dR) * Math.cos(lat1),
                Math.cos(dR) - Math.sin(lat1) * Math.sin(lat2));

        return new RoutePoint(Math.toDegrees(lat2), Math.toDegrees(lon2));
    }
}