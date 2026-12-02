\set ON_ERROR_STOP on
BEGIN;

DO $$
DECLARE
    late_minutes INTEGER;
    cancellation_lead INTEGER;
BEGIN
    SELECT late_after_minutes, cancellation_lead_minutes
    INTO STRICT late_minutes, cancellation_lead
    FROM workflow_rules
    WHERE singleton = TRUE;

    IF late_minutes IS DISTINCT FROM 15 OR cancellation_lead IS DISTINCT FROM 0 THEN
        RAISE EXCEPTION 'workflow rule defaults are %, %; expected 15 and 0', late_minutes, cancellation_lead;
    END IF;

    UPDATE workflow_rules SET late_after_minutes = 19 WHERE singleton = TRUE;
    IF (SELECT late_after_minutes FROM workflow_rules WHERE singleton = TRUE) <> 19 THEN
        RAISE EXCEPTION 'valid late threshold could not be configured';
    END IF;

    BEGIN
        UPDATE workflow_rules SET late_after_minutes = 20 WHERE singleton = TRUE;
        RAISE EXCEPTION 'late threshold above the allowed range was accepted';
    EXCEPTION WHEN check_violation THEN
        NULL;
    END;

    IF (SELECT late_after_minutes FROM workflow_rules WHERE singleton = TRUE) <> 19 THEN
        RAISE EXCEPTION 'rejected threshold update changed the configured value';
    END IF;
END $$;

ROLLBACK;
