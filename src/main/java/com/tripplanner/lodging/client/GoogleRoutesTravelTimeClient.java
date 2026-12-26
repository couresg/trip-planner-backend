package com.tripplanner.lodging.client;

import com.tripplanner.lodging.domain.GeoPoint;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Google Routes API computeRoutes 실제 호출. external.google.mock=false일 때만 등록된다.
 * 필드 마스크 routes.duration만 받는다. 경로 없음·비정상 응답·네트워크 오류는 예외 없이 빈 값(호출자가 추정값으로 대신).
 */
@Component
@ConditionalOnProperty(name = "external.google.mock", havingValue = "false")
public class GoogleRoutesTravelTimeClient implements TravelTimeClient {

    private static final Logger log = LoggerFactory.getLogger(GoogleRoutesTravelTimeClient.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    /** Routes의 Duration 직렬화: "123s" 또는 "123.5s" */
    private static final Pattern DURATION = Pattern.compile("(\\d+)(?:\\.\\d+)?s");

    private final RestClient restClient;

    @Autowired
    public GoogleRoutesTravelTimeClient(GoogleProperties properties) {
        this(RestClient.builder().requestFactory(GooglePlacesLodgingClient.requestFactory(properties)), properties);
    }

    GoogleRoutesTravelTimeClient(RestClient.Builder builder, GoogleProperties properties) {
        if (properties.mapsApiKey().isBlank()) {
            throw new IllegalStateException("external.google.mock=false이면 GOOGLE_MAPS_API_KEY 환경변수가 필요합니다.");
        }
        this.restClient = builder
                .baseUrl(properties.routesBaseUrl())
                .defaultHeader("X-Goog-Api-Key", properties.mapsApiKey())
                .defaultHeader("X-Goog-FieldMask", "routes.duration")
                .build();
    }

    @Override
    public OptionalInt walkMin(GeoPoint from, GeoPoint to) {
        return compute("WALK", from, to);
    }

    @Override
    public OptionalInt driveMin(GeoPoint from, GeoPoint to) {
        return compute("DRIVE", from, to);
    }

    private OptionalInt compute(String travelMode, GeoPoint from, GeoPoint to) {
        Map<String, Object> body = Map.of(
                "origin", waypoint(from),
                "destination", waypoint(to),
                "travelMode", travelMode);
        try {
            String json = restClient.post()
                    .uri("/directions/v2:computeRoutes")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .exchange((request, response) -> response.getStatusCode().is2xxSuccessful()
                            ? new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8)
                            : failed(travelMode, "HTTP " + response.getStatusCode().value()));
            return json == null ? OptionalInt.empty() : parseMinutes(json, travelMode);
        } catch (RestClientException e) {
            log.warn("Routes {} 호출 실패: {}", travelMode, e.getClass().getSimpleName());
            return OptionalInt.empty();
        }
    }

    /** 첫 경로의 duration을 분으로 올림. 경로가 없으면 빈 값. */
    static OptionalInt parseMinutes(String json, String travelMode) {
        try {
            JsonNode duration = MAPPER.readTree(json).path("routes").path(0).path("duration");
            Matcher matcher = DURATION.matcher(duration.asString(""));
            if (!matcher.matches()) {
                log.warn("Routes {} 경로 없음", travelMode);
                return OptionalInt.empty();
            }
            long seconds = Long.parseLong(matcher.group(1));
            return OptionalInt.of((int) Math.ceil(seconds / 60.0));
        } catch (JacksonException | NumberFormatException e) {
            log.warn("Routes {} 응답 해석 실패", travelMode);
            return OptionalInt.empty();
        }
    }

    private static String failed(String travelMode, String reason) {
        log.warn("Routes {} 실패: {}", travelMode, reason);
        return null;
    }

    private static Map<String, Object> waypoint(GeoPoint point) {
        return Map.of("location", Map.of("latLng", Map.of("latitude", point.lat(), "longitude", point.lng())));
    }
}
