package com.recordiq.service.matching.matcher;

import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Compares two "lat,lon" strings via the Haversine formula, scoring 1.0 at
 * distance 0 decaying linearly to 0.0 at radiusMeters. MVP representation only -
 * once canonical Field Mapping exists, a real geo field pair (separate lat/lon
 * columns) should replace this string-splitting approach.
 */
@Component
public class GeoProximityMatcher implements FieldMatcher {

    private static final double EARTH_RADIUS_METERS = 6_371_000;

    @Override
    public double score(String value1, String value2, Map<String, Object> params) {
        if (isBlank(value1) || isBlank(value2)) return 0.0;
        double radiusMeters = doubleParam(params, "radiusMeters", 0);
        if (radiusMeters <= 0) return 0.0;

        double[] p1 = parseLatLon(value1);
        double[] p2 = parseLatLon(value2);
        if (p1 == null || p2 == null) return 0.0;

        double distance = haversineMeters(p1[0], p1[1], p2[0], p2[1]);
        if (distance > radiusMeters) return 0.0;
        return 1.0 - (distance / radiusMeters);
    }

    private double[] parseLatLon(String value) {
        String[] parts = value.trim().split(",");
        if (parts.length != 2) return null;
        try {
            return new double[]{Double.parseDouble(parts[0].trim()), Double.parseDouble(parts[1].trim())};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_METERS * c;
    }

    private double doubleParam(Map<String, Object> params, String key, double fallback) {
        if (params == null || !params.containsKey(key)) return fallback;
        Object v = params.get(key);
        return v instanceof Number n ? n.doubleValue() : fallback;
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}