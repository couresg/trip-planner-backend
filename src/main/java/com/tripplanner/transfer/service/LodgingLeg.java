package com.tripplanner.transfer.service;

import com.tripplanner.transfer.domain.TransportRoute;
import com.tripplanner.trip.domain.Trip;

/**
 * 지역 대표 좌표 ↔ 숙소 구간 (docs/API_SPEC.md 4장 머리말). 대중교통은 노선 도보에, 택시·차량 호출은 승차 시간에 더한다.
 * 숙소가 없는 여행은 모두 0이라 기존 계산과 같다.
 */
record LodgingLeg(int walkMin, int driveMin) {

    static LodgingLeg of(Trip trip) {
        return new LodgingLeg(trip.lodgingWalkMin(), trip.lodgingDriveMin());
    }

    /** 노선 도보 + 숙소 도보 (택시·차량 호출은 노선 도보 그대로) */
    int walkMin(TransportRoute route) {
        return route.getWalkMin() + (route.getMode().isOnDemand() ? 0 : walkMin);
    }

    /** 노선 승차 시간 + 숙소 차량 시간 (대중교통은 승차 시간 그대로) */
    int durationMin(TransportRoute route) {
        return route.getDurationMin() + (route.getMode().isOnDemand() ? driveMin : 0);
    }

    /** 이 노선에 더한 숙소 구간 분 */
    int legMin(TransportRoute route) {
        return route.getMode().isOnDemand() ? driveMin : walkMin;
    }
}
