package com.tripplanner.lodging.api;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tripplanner.lodging.api.LodgingSearchResponse.NearestArea;
import com.tripplanner.lodging.client.LodgingProviderException;
import com.tripplanner.lodging.service.LodgingService;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(LodgingController.class)
class LodgingControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    LodgingService lodgingService;

    @Test
    @DisplayName("검색 결과를 명세 형식(placeId, 이름, 주소, 좌표, 가까운 지역)으로 준다")
    void search() throws Exception {
        given(lodgingService.search("OSA", "크로스 호텔")).willReturn(List.of(new LodgingSearchResponse("ChIJabc",
                "크로스 호텔 오사카", "일본 오사카부", 34.6703, 135.5017, new NearestArea(11L, "난바", 437))));

        mockMvc.perform(get("/api/v1/cities/OSA/lodgings").param("q", "크로스 호텔"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].placeId").value("ChIJabc"))
                .andExpect(jsonPath("$[0].name").value("크로스 호텔 오사카"))
                .andExpect(jsonPath("$[0].address").value("일본 오사카부"))
                .andExpect(jsonPath("$[0].lat").value(34.6703))
                .andExpect(jsonPath("$[0].nearestArea.nameKo").value("난바"))
                .andExpect(jsonPath("$[0].nearestArea.distanceM").value(437));
    }

    @Test
    @DisplayName("도시 코드 형식 오류·검색어 누락은 400 VALIDATION_FAILED")
    void invalid() throws Exception {
        mockMvc.perform(get("/api/v1/cities/osa/lodgings").param("q", "호텔"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mockMvc.perform(get("/api/v1/cities/OSA/lodgings"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        verifyNoInteractions(lodgingService);
    }

    @Test
    @DisplayName("Places 장애는 503 LODGING_PROVIDER_UNAVAILABLE")
    void providerDown() throws Exception {
        given(lodgingService.search("OSA", "호텔")).willThrow(new LodgingProviderException("down", null));

        mockMvc.perform(get("/api/v1/cities/OSA/lodgings").param("q", "호텔"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("LODGING_PROVIDER_UNAVAILABLE"));
    }
}
