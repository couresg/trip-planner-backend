-- 실제 숙소 위치 (Google Places). 숙소를 고르지 않은 여행은 모두 NULL이다.
-- 기존 여행 행이 있으므로 NULL 허용으로 추가한다(out-of-order로 시드보다 나중에 실행될 수 있음).
ALTER TABLE trip
    ADD COLUMN lodging_place_id  VARCHAR(300) NULL AFTER area_id,
    ADD COLUMN lodging_name      VARCHAR(200) NULL AFTER lodging_place_id,
    ADD COLUMN lodging_address   VARCHAR(300) NULL AFTER lodging_name,
    ADD COLUMN lodging_lat       DECIMAL(9, 6) NULL AFTER lodging_address,
    ADD COLUMN lodging_lng       DECIMAL(9, 6) NULL AFTER lodging_lat,
    ADD COLUMN lodging_walk_min  INT NULL AFTER lodging_lng,
    ADD COLUMN lodging_drive_min INT NULL AFTER lodging_walk_min,
    ADD COLUMN lodging_estimated BOOLEAN NULL AFTER lodging_drive_min;
