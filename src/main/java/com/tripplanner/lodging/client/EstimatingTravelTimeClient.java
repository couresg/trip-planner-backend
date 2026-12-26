package com.tripplanner.lodging.client;

import com.tripplanner.lodging.domain.GeoPoint;
import java.util.OptionalInt;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * external.google.mock=true(기본)일 때 쓰는 소요 시간. Routes를 부르지 않고 항상 빈 값을 돌려줘
 * LodgingService가 직선거리 추정값(estimated=true)을 쓰게 한다. 실제 호출 실패와 같은 경로를 탄다.
 */
@Component
@ConditionalOnProperty(name = "external.google.mock", havingValue = "true", matchIfMissing = true)
public class EstimatingTravelTimeClient implements TravelTimeClient {

    @Override
    public OptionalInt walkMin(GeoPoint from, GeoPoint to) {
        return OptionalInt.empty();
    }

    @Override
    public OptionalInt driveMin(GeoPoint from, GeoPoint to) {
        return OptionalInt.empty();
    }
}
