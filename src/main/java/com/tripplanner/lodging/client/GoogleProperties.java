package com.tripplanner.lodging.client;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Google Places(New)·Routes 서버 측 설정. mapsApiKey는 환경변수 GOOGLE_MAPS_API_KEY로만 주입한다.
 * mock=true(기본)이면 목업 구현이 등록되고 키가 필요 없다.
 */
@ConfigurationProperties(prefix = "external.google")
public record GoogleProperties(
        boolean mock,
        String mapsApiKey,
        String placesBaseUrl,
        String routesBaseUrl,
        Duration connectTimeout,
        Duration readTimeout) {

    public GoogleProperties {
        mapsApiKey = mapsApiKey == null ? "" : mapsApiKey;
        placesBaseUrl = placesBaseUrl == null || placesBaseUrl.isBlank()
                ? "https://places.googleapis.com/v1" : placesBaseUrl;
        routesBaseUrl = routesBaseUrl == null || routesBaseUrl.isBlank()
                ? "https://routes.googleapis.com" : routesBaseUrl;
        connectTimeout = connectTimeout == null ? Duration.ofSeconds(3) : connectTimeout;
        readTimeout = readTimeout == null ? Duration.ofSeconds(5) : readTimeout;
    }

    /** API 키가 로그에 남지 않도록 가린다. */
    @Override
    public String toString() {
        return "GoogleProperties[mock=" + mock + ", placesBaseUrl=" + placesBaseUrl + ", routesBaseUrl="
                + routesBaseUrl + ", connectTimeout=" + connectTimeout + ", readTimeout=" + readTimeout
                + ", mapsApiKey=" + (mapsApiKey.isEmpty() ? "" : "***") + "]";
    }
}
