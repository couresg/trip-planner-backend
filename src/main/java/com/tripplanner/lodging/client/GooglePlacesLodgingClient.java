package com.tripplanner.lodging.client;

import com.tripplanner.lodging.domain.GeoPoint;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Google Places API(New) 실제 호출. external.google.mock=false일 때만 등록되고, 키가 비어 있으면 기동 시 실패한다.
 * 키는 X-Goog-Api-Key 헤더로만 보내고, 필드 마스크로 필요한 필드만 받는다(비용).
 * 상세 조회의 404는 "없는 placeId"(빈 값), 그 외 비정상 응답(잘못된·제한된 키의 400 포함)·네트워크 오류는
 * LodgingProviderException. 검색은 숙소(lodging) 유형을 우선하되 주소 검색도 되도록 엄격 필터는 쓰지 않는다.
 */
@Component
@ConditionalOnProperty(name = "external.google.mock", havingValue = "false")
public class GooglePlacesLodgingClient implements LodgingSearchClient {

    private static final Logger log = LoggerFactory.getLogger(GooglePlacesLodgingClient.class);
    private static final String FIELDS = "id,displayName,formattedAddress,location";
    private static final String LANGUAGE = "ko";

    private final RestClient restClient;

    @Autowired
    public GooglePlacesLodgingClient(GoogleProperties properties) {
        this(RestClient.builder().requestFactory(requestFactory(properties)), properties);
    }

    /** 테스트에서 MockRestServiceServer를 바인딩한 builder를 넘길 수 있도록 분리한다. */
    GooglePlacesLodgingClient(RestClient.Builder builder, GoogleProperties properties) {
        if (properties.mapsApiKey().isBlank()) {
            throw new IllegalStateException("external.google.mock=false이면 GOOGLE_MAPS_API_KEY 환경변수가 필요합니다.");
        }
        this.restClient = builder
                .baseUrl(properties.placesBaseUrl())
                .defaultHeader("X-Goog-Api-Key", properties.mapsApiKey())
                .build();
    }

    @Override
    public List<LodgingCandidate> search(String query, GeoPoint biasCenter) {
        Map<String, Object> body = Map.of(
                "textQuery", query,
                "languageCode", LANGUAGE,
                "includedType", "lodging",
                "pageSize", MAX_RESULTS,
                "locationBias", Map.of("circle", Map.of(
                        "center", Map.of("latitude", biasCenter.lat(), "longitude", biasCenter.lng()),
                        "radius", (double) BIAS_RADIUS_METERS)));
        String json = call("searchText", () -> restClient.post()
                .uri("/places:searchText")
                .header("X-Goog-FieldMask", "places." + FIELDS.replace(",", ",places."))
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange((request, response) -> {
                    if (!response.getStatusCode().is2xxSuccessful()) {
                        throw new LodgingProviderException("Places searchText HTTP " + response.getStatusCode().value(),
                                null);
                    }
                    return new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8);
                }));
        return GooglePlacesParser.parseSearch(json).stream().limit(MAX_RESULTS).toList();
    }

    @Override
    public Optional<LodgingCandidate> details(String placeId) {
        String json = call("details", () -> restClient.get()
                .uri("/places/{placeId}?languageCode={lang}", placeId, LANGUAGE)
                .header("X-Goog-FieldMask", FIELDS)
                .exchange((request, response) -> {
                    int status = response.getStatusCode().value();
                    // placeId 형식은 서비스가 미리 검증하므로 400은 키 오류·제한 등 공급자 문제로 본다
                    if (status == 404) {
                        return null;
                    }
                    if (!response.getStatusCode().is2xxSuccessful()) {
                        throw new LodgingProviderException("Places details HTTP " + status, null);
                    }
                    return new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8);
                }));
        return json == null ? Optional.empty() : GooglePlacesParser.parseDetails(json);
    }

    private static String call(String operation, Supplier<String> request) {
        try {
            return request.get();
        } catch (LodgingProviderException e) {
            log.warn("Places {} 실패: {}", operation, e.reason());
            throw e;
        } catch (RestClientException e) {
            log.warn("Places {} 호출 실패: {}", operation, e.getClass().getSimpleName());
            throw new LodgingProviderException("Places " + operation + " 호출 실패", e);
        }
    }

    static JdkClientHttpRequestFactory requestFactory(GoogleProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(properties.readTimeout());
        return factory;
    }
}
