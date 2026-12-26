package com.tripplanner.lodging.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.tripplanner.catalog.domain.Area;
import com.tripplanner.catalog.domain.City;
import com.tripplanner.catalog.repository.AreaRepository;
import com.tripplanner.catalog.service.CatalogService;
import com.tripplanner.common.exception.BusinessException;
import com.tripplanner.common.exception.ErrorCode;
import com.tripplanner.lodging.api.LodgingSearchResponse;
import com.tripplanner.lodging.api.LodgingSearchResponse.NearestArea;
import com.tripplanner.lodging.client.LodgingCandidate;
import com.tripplanner.lodging.client.LodgingProviderException;
import com.tripplanner.lodging.client.LodgingSearchClient;
import com.tripplanner.lodging.client.TravelTimeClient;
import com.tripplanner.lodging.domain.GeoPoint;
import com.tripplanner.lodging.service.LodgingService.ResolvedLodging;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * 오사카 중심(34.6937, 135.5023), 지역 난바(34.6664, 135.5011)·우메다(34.7025, 135.4959).
 * 거리 기대값은 위도 1도 ≈ 111,195m, 경도 1도 ≈ 111,195m × cos(위도)로 손 계산한 값이다.
 */
class LodgingServiceTest {

    /** 난바 대표 좌표에서 정북 1km (위도 +0.0089932도) */
    private static final LodgingCandidate NEAR_NAMBA = new LodgingCandidate("p-namba", "난바 호텔", "주소1",
            new GeoPoint(34.6664 + 0.0089932, 135.5011));
    /** 도시 중심에서 정북 약 70km (위도 +0.63도) → 60km 초과 */
    private static final LodgingCandidate TOO_FAR = new LodgingCandidate("p-far", "먼 호텔", "주소2",
            new GeoPoint(34.6937 + 0.63, 135.5023));

    private final CatalogService catalogService = mock(CatalogService.class);
    private final AreaRepository areaRepository = mock(AreaRepository.class);
    private final LodgingSearchClient searchClient = mock(LodgingSearchClient.class);
    private final TravelTimeClient travelTimeClient = mock(TravelTimeClient.class);
    private LodgingService service;
    private City osaka;

    @BeforeEach
    void setUp() {
        osaka = mock(City.class);
        given(osaka.getId()).willReturn(1L);
        given(osaka.getNameKo()).willReturn("오사카");
        given(osaka.getCenterLat()).willReturn(new BigDecimal("34.693700"));
        given(osaka.getCenterLng()).willReturn(new BigDecimal("135.502300"));
        given(catalogService.getActiveCity("OSA")).willReturn(osaka);
        List<Area> areas = List.of(
                area(11L, "난바", "34.666400", "135.501100"),
                area(12L, "우메다", "34.702500", "135.495900"));
        given(areaRepository.findAllByCityIdOrderBySortOrderAscIdAsc(1L)).willReturn(areas);
        service = new LodgingService(catalogService, areaRepository, searchClient, travelTimeClient,
                LodgingProperties.defaults());
    }

    // ===== 검색 =====

    @Test
    @DisplayName("검색어 앞뒤 공백을 지우고 도시 중심을 기준점으로 검색하며, 60km 밖 장소는 빼고 가장 가까운 지역을 붙인다")
    void search() {
        given(searchClient.search("난바 호텔", new GeoPoint(34.6937, 135.5023)))
                .willReturn(List.of(NEAR_NAMBA, TOO_FAR));

        List<LodgingSearchResponse> result = service.search("OSA", "  난바 호텔 ");

        // 난바까지 1000m, 우메다까지는 위도 차 0.0271도(≈3.0km) 이상이므로 난바가 가깝다
        assertThat(result).containsExactly(new LodgingSearchResponse("p-namba", "난바 호텔", "주소1",
                34.6664 + 0.0089932, 135.5011, new NearestArea(11L, "난바", 1000)));
    }

    @Test
    @DisplayName("같은 도시·검색어는 캐시해서 공급자를 한 번만 부르고, 장애는 캐시하지 않는다")
    void searchCache() {
        given(searchClient.search(anyString(), any()))
                .willThrow(new LodgingProviderException("down", null))
                .willReturn(List.of(NEAR_NAMBA));

        assertThatThrownBy(() -> service.search("OSA", "호텔"))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.LODGING_PROVIDER_UNAVAILABLE));
        service.search("OSA", "호텔");
        service.search("OSA", " 호텔 ");

        verify(searchClient, times(2)).search(anyString(), any());

        // 대소문자·연속 공백만 다른 검색어도 같은 캐시를 쓴다
        service.search("OSA", "Cross Hotel");
        service.search("OSA", "cross   HOTEL");
        verify(searchClient, times(3)).search(anyString(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "a", " a "})
    @DisplayName("검색어가 2자 미만이면 VALIDATION_FAILED이고 공급자를 부르지 않는다")
    void searchTooShort(String query) {
        assertThatThrownBy(() -> service.search("OSA", query))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.VALIDATION_FAILED));
        verify(searchClient, never()).search(anyString(), any());
    }

    @Test
    @DisplayName("검색어가 100자를 넘으면 VALIDATION_FAILED다")
    void searchTooLong() {
        assertThat(service.search("OSA", "가".repeat(100))).isEmpty();
        assertThatThrownBy(() -> service.search("OSA", "가".repeat(101)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.VALIDATION_FAILED));
    }

    // ===== 확정 =====

    @Test
    @DisplayName("상세로 다시 확인한 좌표에서 가장 가까운 지역을 고르고, 그 대표 좌표에서 숙소까지 Routes 도보·차량 분을 쓴다")
    void resolveWithRoutes() {
        given(searchClient.details("p-namba")).willReturn(Optional.of(NEAR_NAMBA));
        GeoPoint nambaPoint = new GeoPoint(34.6664, 135.5011);
        given(travelTimeClient.walkMin(nambaPoint, NEAR_NAMBA.location())).willReturn(OptionalInt.of(14));
        given(travelTimeClient.driveMin(nambaPoint, NEAR_NAMBA.location())).willReturn(OptionalInt.of(6));

        ResolvedLodging resolved = service.resolve(osaka, "p-namba");

        assertThat(resolved.area().getId()).isEqualTo(11L);
        assertThat(resolved.lodging().getPlaceId()).isEqualTo("p-namba");
        assertThat(resolved.lodging().getName()).isEqualTo("난바 호텔");
        assertThat(resolved.lodging().getAddress()).isEqualTo("주소1");
        assertThat(resolved.lodging().getLat()).isEqualByComparingTo("34.675393");
        assertThat(resolved.lodging().getWalkMin()).isEqualTo(14);
        assertThat(resolved.lodging().getDriveMin()).isEqualTo(6);
        assertThat(resolved.lodging().isEstimated()).isFalse();
        assertThat(service.isFarFromArea(resolved.lodging())).isFalse();
    }

    @Test
    @DisplayName("Routes가 실패하면 직선거리 추정값(1km: 도보 17분, 차량 8분)을 쓰고 estimated다")
    void resolveFallsBackToEstimate() {
        given(searchClient.details("p-namba")).willReturn(Optional.of(NEAR_NAMBA));
        given(travelTimeClient.walkMin(any(), any())).willReturn(OptionalInt.of(14));
        given(travelTimeClient.driveMin(any(), any())).willReturn(OptionalInt.empty());

        ResolvedLodging resolved = service.resolve(osaka, "p-namba");

        assertThat(resolved.lodging().getWalkMin()).isEqualTo(14);
        assertThat(resolved.lodging().getDriveMin()).isEqualTo(8);
        assertThat(resolved.lodging().isEstimated()).isTrue();
    }

    @Test
    @DisplayName("숙소 도보가 25분을 넘으면 지역 역에서 멀다고 표시한다")
    void farFromArea() {
        given(searchClient.details("p-namba")).willReturn(Optional.of(NEAR_NAMBA));
        given(travelTimeClient.walkMin(any(), any())).willReturn(OptionalInt.of(26), OptionalInt.of(25));
        given(travelTimeClient.driveMin(any(), any())).willReturn(OptionalInt.of(9));

        assertThat(service.isFarFromArea(service.resolve(osaka, "p-namba").lodging())).isTrue();
        assertThat(service.isFarFromArea(service.resolve(osaka, "p-namba").lodging())).isFalse();
    }

    @Test
    @DisplayName("도시 중심에서 60km를 넘는 숙소는 VALIDATION_FAILED, 없는 placeId는 LODGING_NOT_FOUND다")
    void resolveRejects() {
        given(searchClient.details("p-far")).willReturn(Optional.of(TOO_FAR));
        given(searchClient.details("p-gone")).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.resolve(osaka, "p-far"))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.errorCode()).isEqualTo(ErrorCode.VALIDATION_FAILED);
                    assertThat(e.getMessage()).contains("오사카");
                });
        assertThatThrownBy(() -> service.resolve(osaka, "p-gone"))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.LODGING_NOT_FOUND));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "../x", "a b", "한글"})
    @DisplayName("placeId 형식이 틀리면 공급자를 부르지 않고 VALIDATION_FAILED다")
    void resolveInvalidPlaceId(String placeId) {
        assertThatThrownBy(() -> service.resolve(osaka, placeId))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.VALIDATION_FAILED));
        verify(searchClient, never()).details(anyString());
    }

    private static Area area(long id, String name, String lat, String lng) {
        Area area = mock(Area.class);
        given(area.getId()).willReturn(id);
        given(area.getNameKo()).willReturn(name);
        given(area.getLat()).willReturn(new BigDecimal(lat));
        given(area.getLng()).willReturn(new BigDecimal(lng));
        return area;
    }
}
