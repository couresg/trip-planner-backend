package com.tripplanner.lodging.client;

import com.tripplanner.lodging.domain.GeoPoint;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * external.google.mock=true(기본)일 때 쓰는 숙소 검색. classpath:fixtures/google-places/lodgings.json(Places 응답 형식)에서
 * 이름·주소에 검색어(공백 무시, 대소문자 무시)가 들어 있는 장소를 biasCenter에서 가까운 순으로 최대 5개 돌려준다.
 */
@Component
@ConditionalOnProperty(name = "external.google.mock", havingValue = "true", matchIfMissing = true)
public class MockLodgingSearchClient implements LodgingSearchClient {

    static final String FIXTURE = "fixtures/google-places/lodgings.json";

    private final List<LodgingCandidate> places;

    public MockLodgingSearchClient() {
        this.places = GooglePlacesParser.parseSearch(read());
    }

    @Override
    public List<LodgingCandidate> search(String query, GeoPoint biasCenter) {
        String needle = normalize(query);
        return places.stream()
                .filter(p -> normalize(p.name()).contains(needle) || normalize(p.address()).contains(needle))
                .sorted(Comparator.comparingDouble(p -> p.location().distanceMeters(biasCenter)))
                .limit(MAX_RESULTS)
                .toList();
    }

    @Override
    public Optional<LodgingCandidate> details(String placeId) {
        return places.stream().filter(p -> p.placeId().equals(placeId)).findFirst();
    }

    private static String normalize(String text) {
        return text.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    private static String read() {
        try {
            return new ClassPathResource(FIXTURE).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
