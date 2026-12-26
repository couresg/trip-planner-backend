package com.tripplanner.lodging.client;

import com.tripplanner.lodging.domain.GeoPoint;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Places API(New) 응답 해석. 실제 클라이언트와 목업 fixture가 같은 형식을 쓴다.
 * id·이름·좌표 중 하나라도 없는 장소는 건너뛴다(주소는 없으면 빈 문자열).
 */
final class GooglePlacesParser {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private GooglePlacesParser() {
    }

    /** Text Search 응답 {"places": [...]}. places가 없으면(결과 없음) 빈 목록. */
    static List<LodgingCandidate> parseSearch(String body) {
        JsonNode places = read(body).path("places");
        List<LodgingCandidate> result = new ArrayList<>();
        for (JsonNode place : places) {
            parsePlace(place).ifPresent(result::add);
        }
        return result;
    }

    /** Place Details 응답 (장소 객체 하나). */
    static Optional<LodgingCandidate> parseDetails(String body) {
        return parsePlace(read(body));
    }

    static Optional<LodgingCandidate> parsePlace(JsonNode place) {
        String id = place.path("id").asString("");
        String name = place.path("displayName").path("text").asString("");
        JsonNode location = place.path("location");
        if (id.isBlank() || name.isBlank() || !location.path("latitude").isNumber()
                || !location.path("longitude").isNumber()) {
            return Optional.empty();
        }
        return Optional.of(new LodgingCandidate(id, name, place.path("formattedAddress").asString(""),
                new GeoPoint(location.path("latitude").asDouble(), location.path("longitude").asDouble())));
    }

    private static JsonNode read(String body) {
        try {
            return MAPPER.readTree(body);
        } catch (JacksonException e) {
            throw new LodgingProviderException("Places 응답 해석 실패", e);
        }
    }
}
