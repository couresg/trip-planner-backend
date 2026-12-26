package com.tripplanner.trip.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 여행 숙소 (V4). 지역 대표 좌표 ↔ 숙소 도보·차량 분을 생성 때 계산해 함께 저장한다.
 * 모든 컬럼이 NULL이면 Hibernate가 null로 읽는다(숙소 없는 여행). 이름·주소는 로그에 남기지 않도록 toString을 두지 않는다.
 */
@Embeddable
public class Lodging {

    @Column(name = "lodging_place_id", length = 300)
    private String placeId;

    @Column(name = "lodging_name", length = 200)
    private String name;

    @Column(name = "lodging_address", length = 300)
    private String address;

    @Column(name = "lodging_lat", precision = 9, scale = 6)
    private BigDecimal lat;

    @Column(name = "lodging_lng", precision = 9, scale = 6)
    private BigDecimal lng;

    @Column(name = "lodging_walk_min")
    private Integer walkMin;

    @Column(name = "lodging_drive_min")
    private Integer driveMin;

    @Column(name = "lodging_estimated")
    private Boolean estimated;

    protected Lodging() {
    }

    public Lodging(String placeId, String name, String address, double lat, double lng, int walkMin, int driveMin,
            boolean estimated) {
        this.placeId = placeId;
        this.name = truncate(name, 200);
        this.address = truncate(address, 300);
        this.lat = BigDecimal.valueOf(lat).setScale(6, RoundingMode.HALF_UP);
        this.lng = BigDecimal.valueOf(lng).setScale(6, RoundingMode.HALF_UP);
        this.walkMin = walkMin;
        this.driveMin = driveMin;
        this.estimated = estimated;
    }

    /** 컬럼 길이(문자 수)에 맞춰 자른다. 이모지 등 보조 문자가 반으로 갈리지 않도록 코드 포인트 단위로 자른다. */
    static String truncate(String value, int max) {
        if (value.codePointCount(0, value.length()) <= max) {
            return value;
        }
        return value.substring(0, value.offsetByCodePoints(0, max));
    }

    public String getPlaceId() {
        return placeId;
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    public BigDecimal getLat() {
        return lat;
    }

    public BigDecimal getLng() {
        return lng;
    }

    public int getWalkMin() {
        return walkMin;
    }

    public int getDriveMin() {
        return driveMin;
    }

    public boolean isEstimated() {
        return Boolean.TRUE.equals(estimated);
    }
}
