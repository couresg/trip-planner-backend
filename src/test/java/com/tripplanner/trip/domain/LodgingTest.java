package com.tripplanner.trip.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LodgingTest {

    @Test
    @DisplayName("길이 제한은 코드 포인트 기준이라 이모지를 반으로 자르지 않는다")
    void truncateByCodePoints() {
        String name = "가".repeat(199) + "🏨" + "끝";

        String truncated = Lodging.truncate(name, 200);

        assertThat(truncated).isEqualTo("가".repeat(199) + "🏨");
        assertThat(truncated.codePointCount(0, truncated.length())).isEqualTo(200);
        assertThat(Lodging.truncate("짧은 이름", 200)).isEqualTo("짧은 이름");
    }
}
