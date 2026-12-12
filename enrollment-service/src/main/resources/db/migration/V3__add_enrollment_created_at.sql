ALTER TABLE enrollment ADD COLUMN created_at TIMESTAMPTZ;

UPDATE enrollment
SET created_at = COALESCE(
    (SELECT MIN(h.occurred_at)
     FROM enrollment_status_history h
     WHERE h.enrollment_id = enrollment.id
       AND h.source = 'REQUESTED'),
    NOW()
)
WHERE created_at IS NULL;

ALTER TABLE enrollment ALTER COLUMN created_at SET NOT NULL;
CREATE INDEX ix_enrollment_student_created_at ON enrollment (student_id, created_at DESC, id DESC);
