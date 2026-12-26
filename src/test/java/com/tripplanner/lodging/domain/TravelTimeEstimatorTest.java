package com.tripplanner.lodging.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TravelTimeEstimatorTest {

    /** 경선을 따라 위도 1도 ≈ 111,195m (지구 반지름 6,371km). 1km ≈ 0.0089932도. */
    private static final GeoPoint NAMBA = new GeoPoint(34.6664, 135.5011);
    private static final GeoPoint ONE_KM_NORTH = new GeoPoint(34.6664 + 0.0089932, 135.5011);

    @Test
    @DisplayName("같은 경선 위 위도 0.0089932도 차이는 약 1km다")
    void distance() {
        assertThat(NAMBA.distanceMeters(ONE_KM_NORTH)).isCloseTo(1000, within(1.0));
        assertThat(NAMBA.distanceMeters(NAMBA)).isZero();
    }

    @Test
    @DisplayName("1km 도보는 1300m ÷ 분당 80m = 16.25 → 17분, 차량은 1400m ÷ 분당 333m = 4.2 → 5분 + 3분 = 8분")
    void estimateOneKm() {
        assertThat(TravelTimeEstimator.walkMin(NAMBA, ONE_KM_NORTH)).isEqualTo(17);
        assertThat(TravelTimeEstimator.driveMin(NAMBA, ONE_KM_NORTH)).isEqualTo(8);
    }

    @Test
    @DisplayName("같은 지점이면 도보 0분, 차량은 승하차 3분")
    void samePoint() {
        assertThat(TravelTimeEstimator.walkMin(NAMBA, NAMBA)).isZero();
        assertThat(TravelTimeEstimator.driveMin(NAMBA, NAMBA)).isEqualTo(3);
    }
}
