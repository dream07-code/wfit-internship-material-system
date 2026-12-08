ALTER TABLE intern_batch ADD COLUMN dept_id BIGINT;
CREATE INDEX idx_intern_batch_dept ON intern_batch (dept_id, status, close_at);
