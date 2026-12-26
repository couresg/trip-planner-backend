package com.tripplanner.trip.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.tripplanner.trip.domain.FlightSource;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/** 시각은 해당 공항의 현지 오프셋으로 내려준다 (revised ?? scheduled). */
public record TripDetailResponse(
        String tripId,
        CityInfo city,
        AreaInfo area,
        LodgingInfo lodging,
        LocalDate startDate,
        LocalDate endDate,
        Outbound outbound,
        @JsonProperty("return") Return returnFlight) {

    public record CityInfo(String code, String nameKo, String timezone) {
    }

    public record AreaInfo(Long id, String nameKo, double lat, double lng) {
    }

    /** 숙소를 고르지 않은 여행은 lodging 자체가 null. walkMin·driveMin은 area 대표 좌표 ↔ 숙소. */
    public record LodgingInfo(String name, String address, double lat, double lng, int walkMin, int driveMin,
            boolean estimated, boolean farFromArea) {
    }

    public record Outbound(String flightNo, String arrivalAirport, OffsetDateTime arrivalAt, FlightSource source,
            String status) {
    }

    public record Return(String flightNo, String departureAirport, OffsetDateTime departureAt, FlightSource source,
            String status) {
    }
}
