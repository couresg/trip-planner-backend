package com.tripplanner.lodging.domain;

/**
 * Routes를 쓸 수 없을 때(목업, 호출 실패) 직선거리로 소요 시간을 추정한다 (docs/PRD.md 숙소 위치 가정).
 * 도보: 거리 × 1.3(우회) ÷ 분당 80m, 차량: 거리 × 1.4 ÷ 시속 20km + 3분(승하차). 모두 올림.
 */
public final class TravelTimeEstimator {

    static final double WALK_DETOUR = 1.3;
    static final double WALK_METERS_PER_MIN = 80;
    static final double DRIVE_DETOUR = 1.4;
    static final double DRIVE_METERS_PER_MIN = 20_000.0 / 60;
    static final int DRIVE_OVERHEAD_MIN = 3;

    private TravelTimeEstimator() {
    }

    public static int walkMin(GeoPoint from, GeoPoint to) {
        return (int) Math.ceil(from.distanceMeters(to) * WALK_DETOUR / WALK_METERS_PER_MIN);
    }

    public static int driveMin(GeoPoint from, GeoPoint to) {
        return (int) Math.ceil(from.distanceMeters(to) * DRIVE_DETOUR / DRIVE_METERS_PER_MIN) + DRIVE_OVERHEAD_MIN;
    }
}
