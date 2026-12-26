package com.tripplanner.lodging.api;

import com.tripplanner.catalog.api.CatalogController;
import com.tripplanner.lodging.service.LodgingService;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cities")
public class LodgingController {

    private final LodgingService lodgingService;

    public LodgingController(LodgingService lodgingService) {
        this.lodgingService = lodgingService;
    }

    /** 숙소 검색 (Google Places). 검색어 길이(2~100자, 앞뒤 공백 제외)는 서비스가 검증한다. */
    @GetMapping("/{cityCode}/lodgings")
    public List<LodgingSearchResponse> search(
            @PathVariable @Pattern(regexp = CatalogController.CITY_CODE_PATTERN,
                    message = CatalogController.CITY_CODE_MESSAGE) String cityCode,
            @RequestParam String q) {
        return lodgingService.search(cityCode, q);
    }
}
