package com.tripplanner.lodging.client;

import com.tripplanner.common.exception.BusinessException;
import com.tripplanner.common.exception.ErrorCode;

/**
 * Places 장애(한도 초과, 5xx, 네트워크 오류, 응답 해석 실패). LODGING_PROVIDER_UNAVAILABLE(503)로 응답하며,
 * 원인(reason)은 응답에 넣지 않고 클라이언트가 WARN 로그로만 남긴다.
 */
public class LodgingProviderException extends BusinessException {

    private final String reason;

    public LodgingProviderException(String reason, Throwable cause) {
        super(ErrorCode.LODGING_PROVIDER_UNAVAILABLE, "숙소 검색 서비스에 일시적인 문제가 있습니다. 숙소 지역을 직접 골라 주세요.");
        this.reason = reason;
        if (cause != null) {
            initCause(cause);
        }
    }

    public String reason() {
        return reason;
    }
}
