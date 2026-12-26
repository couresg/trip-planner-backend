package com.tripplanner.lodging.client;

import com.tripplanner.lodging.domain.GeoPoint;
import java.util.List;
import java.util.Optional;

/** 숙소 검색 공급자 (Google Places 또는 목업). 장애는 LodgingProviderException. */
public interface LodgingSearchClient {

    /** 결과 수 상한 */
    int MAX_RESULTS = 5;
    /** 위치 우선 반경 (Places locationBias 원의 최대값) */
    int BIAS_RADIUS_METERS = 50_000;

    /** biasCenter 주변을 우선한 검색 결과, 최대 MAX_RESULTS개. 없으면 빈 목록. */
    List<LodgingCandidate> search(String query, GeoPoint biasCenter);

    /** placeId의 현재 정보. 없는 placeId면 빈 값. */
    Optional<LodgingCandidate> details(String placeId);
}
