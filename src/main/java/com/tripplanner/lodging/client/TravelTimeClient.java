package com.tripplanner.lodging.client;

import com.tripplanner.lodging.domain.GeoPoint;
import java.util.OptionalInt;

/** 두 지점의 소요 시간(분, 올림). 경로가 없거나 호출이 실패하면 빈 값 (호출자가 추정값으로 대신한다). */
public interface TravelTimeClient {

    OptionalInt walkMin(GeoPoint from, GeoPoint to);

    OptionalInt driveMin(GeoPoint from, GeoPoint to);
}
