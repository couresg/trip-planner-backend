package com.tripplanner.lodging.api;

/** 숙소 검색 결과 하나. nearestArea는 도시에 숙소 지역이 없으면 null. */
public record LodgingSearchResponse(String placeId, String name, String address, double lat, double lng,
        NearestArea nearestArea) {

    /** 직선거리로 가장 가까운 숙소 지역과 그 대표 좌표까지 거리(m, 반올림) */
    public record NearestArea(long id, String nameKo, long distanceM) {
    }
}
