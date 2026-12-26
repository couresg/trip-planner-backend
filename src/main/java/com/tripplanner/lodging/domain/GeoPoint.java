package com.tripplanner.lodging.domain;

import java.math.BigDecimal;

/** 위경도(도). 거리 계산은 구면 근사(haversine)라 수 km 범위에서 오차가 1% 안쪽이다. */
public record GeoPoint(double lat, double lng) {

    private static final double EARTH_RADIUS_M = 6_371_000;

    public static GeoPoint of(BigDecimal lat, BigDecimal lng) {
        return new GeoPoint(lat.doubleValue(), lng.doubleValue());
    }

    /** 두 지점의 직선(대권) 거리, 미터. */
    public double distanceMeters(GeoPoint other) {
        double dLat = Math.toRadians(other.lat - lat);
        double dLng = Math.toRadians(other.lng - lng);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat)) * Math.cos(Math.toRadians(other.lat))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * EARTH_RADIUS_M * Math.asin(Math.min(1, Math.sqrt(a)));
    }
}
