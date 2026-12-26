package com.tripplanner.lodging.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.tripplanner.common.exception.ErrorCode;
import com.tripplanner.lodging.domain.GeoPoint;
import java.net.SocketTimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** MockRestServiceServer로 HTTP 계층만 대체한다. 실제 Google은 호출하지 않는다. */
class GooglePlacesLodgingClientTest {

    private static final String PLACE = """
            {"id": "ChIJabc", "displayName": {"text": "크로스 호텔 오사카", "languageCode": "ko"},
             "formattedAddress": "일본 오사카부", "location": {"latitude": 34.6703, "longitude": 135.5017}}""";

    private MockRestServiceServer server;
    private GooglePlacesLodgingClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new GooglePlacesLodgingClient(builder,
                new GoogleProperties(false, "test-key", "https://places.test/v1", null, null, null));
    }

    @Test
    @DisplayName("검색은 키·필드 마스크를 헤더로, 검색어·한국어·도시 중심 위치 우선을 본문으로 보내고 결과를 후보로 바꾼다")
    void search() {
        server.expect(requestTo("https://places.test/v1/places:searchText"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Goog-Api-Key", "test-key"))
                .andExpect(header("X-Goog-FieldMask",
                        "places.id,places.displayName,places.formattedAddress,places.location"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.textQuery").value("크로스 호텔"))
                .andExpect(jsonPath("$.languageCode").value("ko"))
                .andExpect(jsonPath("$.includedType").value("lodging"))
                .andExpect(jsonPath("$.strictTypeFiltering").doesNotExist())
                .andExpect(jsonPath("$.pageSize").value(5))
                .andExpect(jsonPath("$.locationBias.circle.center.latitude").value(34.6937))
                .andExpect(jsonPath("$.locationBias.circle.radius").value(50000.0))
                .andRespond(withSuccess("""
                        {"places": [%s, {"id": "no-location", "displayName": {"text": "좌표 없음"}}]}"""
                        .formatted(PLACE), MediaType.APPLICATION_JSON));

        assertThat(client.search("크로스 호텔", new GeoPoint(34.6937, 135.5023)))
                .containsExactly(new LodgingCandidate("ChIJabc", "크로스 호텔 오사카", "일본 오사카부",
                        new GeoPoint(34.6703, 135.5017)));
        server.verify();
    }

    @Test
    @DisplayName("검색 결과가 없으면(places 없음) 빈 목록이다")
    void searchEmpty() {
        server.expect(requestTo("https://places.test/v1/places:searchText"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThat(client.search("없는 호텔", new GeoPoint(34.6937, 135.5023))).isEmpty();
    }

    @Test
    @DisplayName("상세는 placeId 경로에 한국어로 요청하고, 404는 없는 장소(빈 값), 400(잘못된 키 등)은 공급자 장애다")
    void details() {
        server.expect(requestTo("https://places.test/v1/places/ChIJabc?languageCode=ko"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-Goog-FieldMask", "id,displayName,formattedAddress,location"))
                .andRespond(withSuccess(PLACE, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://places.test/v1/places/gone?languageCode=ko"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        server.expect(requestTo("https://places.test/v1/places/badkey?languageCode=ko"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST));

        assertThat(client.details("ChIJabc")).get().extracting(LodgingCandidate::name).isEqualTo("크로스 호텔 오사카");
        assertThat(client.details("gone")).isEmpty();
        assertThatThrownBy(() -> client.details("badkey")).isInstanceOf(LodgingProviderException.class);
    }

    @Test
    @DisplayName("5xx·한도 초과·네트워크 오류는 LODGING_PROVIDER_UNAVAILABLE이다")
    void providerFailure() {
        server.expect(requestTo("https://places.test/v1/places:searchText"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        server.expect(requestTo("https://places.test/v1/places/ChIJabc?languageCode=ko"))
                .andRespond(withException(new SocketTimeoutException("timeout")));

        assertThatThrownBy(() -> client.search("호텔", new GeoPoint(34.6937, 135.5023)))
                .isInstanceOfSatisfying(LodgingProviderException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.LODGING_PROVIDER_UNAVAILABLE));
        assertThatThrownBy(() -> client.details("ChIJabc")).isInstanceOf(LodgingProviderException.class);
    }

    @Test
    @DisplayName("키가 비어 있으면 생성(기동) 시 실패한다")
    void requiresKey() {
        assertThatThrownBy(() -> new GooglePlacesLodgingClient(RestClient.builder(),
                new GoogleProperties(false, "", null, null, null, null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("GOOGLE_MAPS_API_KEY");
    }
}
