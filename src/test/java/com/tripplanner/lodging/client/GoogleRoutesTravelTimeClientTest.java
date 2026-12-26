package com.tripplanner.lodging.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.tripplanner.lodging.domain.GeoPoint;
import java.net.SocketTimeoutException;
import java.util.OptionalInt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GoogleRoutesTravelTimeClientTest {

    private static final String URL = "https://routes.test/directions/v2:computeRoutes";
    private static final GeoPoint FROM = new GeoPoint(34.6664, 135.5011);
    private static final GeoPoint TO = new GeoPoint(34.6703, 135.5017);

    private MockRestServiceServer server;
    private GoogleRoutesTravelTimeClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new GoogleRoutesTravelTimeClient(builder,
                new GoogleProperties(false, "test-key", null, "https://routes.test", null, null));
    }

    @Test
    @DisplayName("도보·차량을 각각 요청하고 첫 경로의 duration 초를 분으로 올림한다 (541s → 10분, 240s → 4분)")
    void walkAndDrive() {
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Goog-Api-Key", "test-key"))
                .andExpect(header("X-Goog-FieldMask", "routes.duration"))
                .andExpect(jsonPath("$.travelMode").value("WALK"))
                .andExpect(jsonPath("$.origin.location.latLng.latitude").value(34.6664))
                .andExpect(jsonPath("$.destination.location.latLng.longitude").value(135.5017))
                .andRespond(withSuccess("{\"routes\": [{\"duration\": \"541s\"}]}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL))
                .andExpect(jsonPath("$.travelMode").value("DRIVE"))
                .andRespond(withSuccess("{\"routes\": [{\"duration\": \"240s\"}]}", MediaType.APPLICATION_JSON));

        assertThat(client.walkMin(FROM, TO)).isEqualTo(OptionalInt.of(10));
        assertThat(client.driveMin(FROM, TO)).isEqualTo(OptionalInt.of(4));
        server.verify();
    }

    @Test
    @DisplayName("경로 없음·비정상 응답·네트워크 오류는 예외 없이 빈 값이다")
    void failuresAreEmpty() {
        server.expect(requestTo(URL)).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        server.expect(requestTo(URL)).andRespond(withException(new SocketTimeoutException("timeout")));
        server.expect(requestTo(URL)).andRespond(withSuccess("not json", MediaType.APPLICATION_JSON));

        assertThat(client.walkMin(FROM, TO)).isEmpty();
        assertThat(client.driveMin(FROM, TO)).isEmpty();
        assertThat(client.walkMin(FROM, TO)).isEmpty();
        assertThat(client.walkMin(FROM, TO)).isEmpty();
    }
}
