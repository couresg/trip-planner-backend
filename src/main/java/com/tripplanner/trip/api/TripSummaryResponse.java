package com.tripplanner.trip.api;

import java.time.LocalDate;

/** lodgingName은 숙소를 고르지 않은 여행이면 null. */
public record TripSummaryResponse(
        String tripId,
        CityRef city,
        AreaRef area,
        String lodgingName,
        LocalDate startDate,
        LocalDate endDate,
        String outboundFlightNo,
        String returnFlightNo) {

    public record CityRef(String code, String nameKo) {
    }

    public record AreaRef(Long id, String nameKo) {
    }
}
