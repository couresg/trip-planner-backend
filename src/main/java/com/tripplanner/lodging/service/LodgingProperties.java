package com.tripplanner.lodging.service;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 숙소 위치 설정 (docs/PRD.md 숙소 위치 가정).
 *
 * @param maxDistanceFromCenterKm 도시 중심에서 이 거리를 넘는 장소는 검색 결과에서 빼고 생성 시 거부한다
 * @param farWalkMin              숙소 도보가 이 값을 넘으면 farFromArea
 * @param searchCacheTtl          같은 (도시, 검색어) 결과를 메모리에 두는 시간
 * @param searchCacheMaxSize      검색 캐시 최대 개수
 */
@ConfigurationProperties(prefix = "app.lodging")
public record LodgingProperties(Integer maxDistanceFromCenterKm, Integer farWalkMin, Duration searchCacheTtl,
        Long searchCacheMaxSize) {

    public LodgingProperties {
        maxDistanceFromCenterKm = maxDistanceFromCenterKm == null ? 60 : maxDistanceFromCenterKm;
        farWalkMin = farWalkMin == null ? 25 : farWalkMin;
        searchCacheTtl = searchCacheTtl == null ? Duration.ofHours(1) : searchCacheTtl;
        searchCacheMaxSize = searchCacheMaxSize == null ? 1_000L : searchCacheMaxSize;
    }

    public static LodgingProperties defaults() {
        return new LodgingProperties(null, null, null, null);
    }
}
