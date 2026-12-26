package com.tripplanner.trip.api;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.tripplanner.catalog.api.CatalogController;
import com.tripplanner.lodging.service.LodgingService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;

/**
 * 편명은 형식 검증(INVALID_FLIGHT_NO)을 FlightNumber.of에 맡기므로 여기서 제약을 두지 않는다.
 * 숙소는 lodgingPlaceId와 areaId 중 하나가 필수이고, 둘 다 있으면 lodgingPlaceId가 우선이다.
 */
public record CreateTripRequest(
        String outboundFlightNo,
        String returnFlightNo,
        @NotNull(message = "필수 값입니다.")
        @Pattern(regexp = CatalogController.CITY_CODE_PATTERN, message = CatalogController.CITY_CODE_MESSAGE)
        String cityCode,
        Long areaId,
        @Pattern(regexp = LodgingService.PLACE_ID_PATTERN, message = "숙소 ID 형식이 올바르지 않습니다.")
        String lodgingPlaceId,
        @NotNull(message = "필수 값입니다.") LocalDate startDate,
        @NotNull(message = "필수 값입니다.") LocalDate endDate,
        @Valid ManualOverride manualOverride) {

    /** 숙소 없이(지역 선택) 만드는 요청. 기존 호출부·테스트용. */
    public CreateTripRequest(String outboundFlightNo, String returnFlightNo, String cityCode, Long areaId,
            LocalDate startDate, LocalDate endDate, ManualOverride manualOverride) {
        this(outboundFlightNo, returnFlightNo, cityCode, areaId, null, startDate, endDate, manualOverride);
    }

    @JsonIgnore
    @AssertTrue(message = "숙소 또는 숙소 지역 중 하나를 선택해 주세요.")
    public boolean isAreaOrLodging() {
        return areaId != null || hasLodging();
    }

    @JsonIgnore
    public boolean hasLodging() {
        return lodgingPlaceId != null && !lodgingPlaceId.isBlank();
    }
}
