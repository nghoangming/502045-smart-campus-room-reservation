\set ON_ERROR_STOP on
BEGIN;

DO $$
DECLARE
    test_room_id BIGINT;
    installed INTEGER;
    usable INTEGER;
BEGIN
    INSERT INTO rooms(room_code, name, status)
    VALUES ('A-UT-CAP', 'Unit test capacity', 'ACTIVE')
    RETURNING room_id INTO test_room_id;

    INSERT INTO seats(room_id, seat_number, status)
    VALUES
        (test_room_id, 1, 'AVAILABLE'),
        (test_room_id, 2, 'MAINTENANCE'),
        (test_room_id, 3, 'UNAVAILABLE');

    SELECT installed_seats, usable_seats
    INTO installed, usable
    FROM room_capacity
    WHERE room_id = test_room_id;

    IF installed IS DISTINCT FROM 3 OR usable IS DISTINCT FROM 1 THEN
        RAISE EXCEPTION 'room_capacity returned installed %, usable %; expected 3 and 1', installed, usable;
    END IF;
END $$;

ROLLBACK;
