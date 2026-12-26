package com.tripplanner.lodging.client;

import com.tripplanner.lodging.domain.GeoPoint;

/** Places 검색·상세에서 받은 숙소 후보. 이름·주소는 로그에 남기지 않도록 toString에서 가린다. */
public record LodgingCandidate(String placeId, String name, String address, GeoPoint location) {

    @Override
    public String toString() {
        return "LodgingCandidate[placeId=" + placeId + "]";
    }
}
