\set ON_ERROR_STOP on
BEGIN;

DO $$
DECLARE
    demo_user_id BIGINT;
    user_auth_version INTEGER;
    valid_session UUID := '00000000-0000-4000-8000-000000000029';
BEGIN
    SELECT user_id, auth_version
    INTO STRICT demo_user_id, user_auth_version
    FROM users
    WHERE user_code = 'admin';

    INSERT INTO auth_sessions(
        session_id, user_id, auth_version, idle_expires_at, absolute_expires_at
    ) VALUES (
        valid_session, demo_user_id, user_auth_version,
        clock_timestamp() + INTERVAL '1 day',
        clock_timestamp() + INTERVAL '30 days'
    );

    INSERT INTO auth_refresh_tokens(token_hash, session_id, expires_at)
    VALUES (repeat('a', 64), valid_session, clock_timestamp() + INTERVAL '1 day');

    BEGIN
        INSERT INTO auth_sessions(
            session_id, user_id, auth_version, idle_expires_at, absolute_expires_at
        ) VALUES (
            '00000000-0000-4000-8000-000000000030', demo_user_id, user_auth_version,
            clock_timestamp() + INTERVAL '31 days',
            clock_timestamp() + INTERVAL '30 days'
        );
        RAISE EXCEPTION 'session idle expiry later than absolute expiry was accepted';
    EXCEPTION WHEN check_violation THEN
        NULL;
    END;

    BEGIN
        INSERT INTO auth_refresh_tokens(token_hash, session_id, expires_at)
        VALUES (repeat('z', 64), valid_session, clock_timestamp() + INTERVAL '1 day');
        RAISE EXCEPTION 'non-hex refresh token hash was accepted';
    EXCEPTION WHEN check_violation THEN
        NULL;
    END;
END $$;

ROLLBACK;
