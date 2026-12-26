package com.tripplanner.lodging.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripplanner.lodging.domain.GeoPoint;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MockLodgingSearchClientTest {

    private static final GeoPoint OSAKA_CENTER = new GeoPoint(34.6937, 135.5023);
    private final MockLodgingSearchClient client = new MockLodgingSearchClient();

    @Test
    @DisplayName("이름에 검색어(공백·대소문자 무시)가 든 장소를 기준점에서 가까운 순으로 최대 5개 준다")
    void searchSortsByDistanceAndLimits() {
        assertThat(client.search("목업호텔", OSAKA_CENTER))
                .extracting(LodgingCandidate::placeId)
                .containsExactly("mock-osa-umeda", "mock-osa-namba", "mock-osa-shinosaka", "mock-osa-tennoji",
                        "mock-osa-bay");
    }

    @Test
    @DisplayName("이름이나 주소가 맞지 않으면 빈 목록이다")
    void searchNoMatch() {
        assertThat(client.search("난바", OSAKA_CENTER)).extracting(LodgingCandidate::placeId)
                .containsExactly("mock-osa-namba");
        assertThat(client.search("없는 호텔", OSAKA_CENTER)).isEmpty();
    }

    @Test
    @DisplayName("상세는 placeId로 찾고, 없으면 빈 값이다")
    void details() {
        assertThat(client.details("mock-fuk-hakata")).get()
                .extracting(LodgingCandidate::name).isEqualTo("목업 호텔 하카타");
        assertThat(client.details("unknown")).isEmpty();
    }
}
