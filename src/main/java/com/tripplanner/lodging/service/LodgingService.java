package com.tripplanner.lodging.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.tripplanner.catalog.domain.Area;
import com.tripplanner.catalog.domain.City;
import com.tripplanner.catalog.repository.AreaRepository;
import com.tripplanner.catalog.service.CatalogService;
import com.tripplanner.common.exception.BusinessException;
import com.tripplanner.common.exception.ErrorCode;
import com.tripplanner.lodging.api.LodgingSearchResponse;
import com.tripplanner.lodging.client.GoogleProperties;
import com.tripplanner.lodging.client.LodgingCandidate;
import com.tripplanner.lodging.client.LodgingSearchClient;
import com.tripplanner.lodging.client.TravelTimeClient;
import com.tripplanner.lodging.domain.GeoPoint;
import com.tripplanner.lodging.domain.TravelTimeEstimator;
import com.tripplanner.trip.domain.Lodging;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Pattern;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;

/**
 * 숙소 검색과 확정 (docs/PRD.md F1 처리 규칙 7, 숙소 위치 가정). 외부 호출이 있으므로 트랜잭션을 걸지 않는다
 * (지역 조회는 리포지토리 기본 읽기 트랜잭션).
 */
@Service
@EnableConfigurationProperties({LodgingProperties.class, GoogleProperties.class})
public class LodgingService {

    static final int MIN_QUERY_LENGTH = 2;
    static final int MAX_QUERY_LENGTH = 100;
    /** Google place_id 형식 (영문·숫자·_·-). 경로에 넣으므로 다른 문자는 받지 않는다. */
    public static final String PLACE_ID_PATTERN = "^[A-Za-z0-9_-]{1,300}$";
    private static final Pattern PLACE_ID = Pattern.compile(PLACE_ID_PATTERN);

    private final CatalogService catalogService;
    private final AreaRepository areaRepository;
    private final LodgingSearchClient searchClient;
    private final TravelTimeClient travelTimeClient;
    private final LodgingProperties properties;
    private final Cache<SearchKey, List<LodgingCandidate>> searchCache;

    public LodgingService(CatalogService catalogService, AreaRepository areaRepository,
            LodgingSearchClient searchClient, TravelTimeClient travelTimeClient, LodgingProperties properties) {
        this.catalogService = catalogService;
        this.areaRepository = areaRepository;
        this.searchClient = searchClient;
        this.travelTimeClient = travelTimeClient;
        this.properties = properties;
        this.searchCache = Caffeine.newBuilder()
                .expireAfterWrite(properties.searchCacheTtl())
                .maximumSize(properties.searchCacheMaxSize())
                .build();
    }

    /**
     * 도시 중심 주변을 우선한 숙소 검색. 도시 중심에서 너무 먼 장소는 뺀다.
     *
     * @throws BusinessException CITY_NOT_FOUND, VALIDATION_FAILED(검색어 길이), LODGING_PROVIDER_UNAVAILABLE
     */
    public List<LodgingSearchResponse> search(String cityCode, String rawQuery) {
        City city = catalogService.getActiveCity(cityCode);
        String query = rawQuery == null ? "" : rawQuery.strip();
        if (query.length() < MIN_QUERY_LENGTH || query.length() > MAX_QUERY_LENGTH) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED,
                    "검색어는 " + MIN_QUERY_LENGTH + "~" + MAX_QUERY_LENGTH + "자로 입력해 주세요.");
        }
        GeoPoint center = center(city);
        // 장애(예외)는 캐시하지 않는다: get의 매핑 함수가 예외를 던지면 값이 저장되지 않는다.
        // 캐시 키는 대소문자·연속 공백을 무시한다 ("Hotel  X"와 "hotel x"는 같은 검색)
        String cacheQuery = query.replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        List<LodgingCandidate> candidates = searchCache.get(new SearchKey(city.getId(), cacheQuery),
                key -> searchClient.search(query, center));
        List<Area> areas = areas(city);
        return candidates.stream()
                .filter(c -> withinCity(c.location(), center))
                .map(c -> toResponse(c, areas))
                .toList();
    }

    /**
     * placeId를 Places에서 다시 확인해 숙소를 확정한다: 가장 가까운 지역과 그 대표 좌표 ↔ 숙소 도보·차량 분.
     * Routes가 실패하면 직선거리 추정값을 쓴다(estimated=true).
     *
     * @throws BusinessException VALIDATION_FAILED(placeId 형식, 도시 밖, 도시에 지역 없음), LODGING_NOT_FOUND,
     *                           LODGING_PROVIDER_UNAVAILABLE
     */
    public ResolvedLodging resolve(City city, String placeId) {
        if (placeId == null || !PLACE_ID.matcher(placeId).matches()) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED, "숙소 ID 형식이 올바르지 않습니다.");
        }
        LodgingCandidate place = searchClient.details(placeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.LODGING_NOT_FOUND, "숙소를 찾을 수 없습니다."));
        if (!withinCity(place.location(), center(city))) {
            throw new BusinessException(ErrorCode.VALIDATION_FAILED,
                    "선택한 숙소가 여행 도시(" + city.getNameKo() + ")에서 너무 멉니다.");
        }
        Area area = nearest(place.location(), areas(city))
                .orElseThrow(() -> new BusinessException(ErrorCode.VALIDATION_FAILED,
                        "여행 도시(" + city.getNameKo() + ")에 숙소 지역 정보가 없습니다."));
        GeoPoint from = GeoPoint.of(area.getLat(), area.getLng());
        OptionalInt walk = travelTimeClient.walkMin(from, place.location());
        OptionalInt drive = travelTimeClient.driveMin(from, place.location());
        boolean estimated = walk.isEmpty() || drive.isEmpty();
        int walkMin = walk.orElseGet(() -> TravelTimeEstimator.walkMin(from, place.location()));
        int driveMin = drive.orElseGet(() -> TravelTimeEstimator.driveMin(from, place.location()));
        Lodging lodging = new Lodging(place.placeId(), place.name(), place.address(), place.location().lat(),
                place.location().lng(), walkMin, driveMin, estimated);
        return new ResolvedLodging(lodging, area);
    }

    /** 숙소 도보가 기준을 넘어 지역 역에서 멀다고 안내해야 하는지 */
    public boolean isFarFromArea(Lodging lodging) {
        return lodging.getWalkMin() > properties.farWalkMin();
    }

    private boolean withinCity(GeoPoint point, GeoPoint center) {
        return point.distanceMeters(center) <= properties.maxDistanceFromCenterKm() * 1000.0;
    }

    private List<Area> areas(City city) {
        return areaRepository.findAllByCityIdOrderBySortOrderAscIdAsc(city.getId());
    }

    /** 직선거리가 같으면 정렬 순서(sort_order, id)가 앞선 지역 */
    private static Optional<Area> nearest(GeoPoint point, List<Area> areas) {
        return areas.stream()
                .min(Comparator.comparingDouble(a -> GeoPoint.of(a.getLat(), a.getLng()).distanceMeters(point)));
    }

    private static LodgingSearchResponse toResponse(LodgingCandidate candidate, List<Area> areas) {
        LodgingSearchResponse.NearestArea nearestArea = nearest(candidate.location(), areas)
                .map(a -> new LodgingSearchResponse.NearestArea(a.getId(), a.getNameKo(),
                        Math.round(GeoPoint.of(a.getLat(), a.getLng()).distanceMeters(candidate.location()))))
                .orElse(null);
        return new LodgingSearchResponse(candidate.placeId(), candidate.name(), candidate.address(),
                candidate.location().lat(), candidate.location().lng(), nearestArea);
    }

    private static GeoPoint center(City city) {
        return GeoPoint.of(city.getCenterLat(), city.getCenterLng());
    }

    /** 확정한 숙소와 여행 지역(숙소에서 가장 가까운 지역) */
    public record ResolvedLodging(Lodging lodging, Area area) {
    }

    private record SearchKey(long cityId, String query) {
    }
}
