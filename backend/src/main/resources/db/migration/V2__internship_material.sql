CREATE TABLE material_type_config (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    material_code VARCHAR(32) NOT NULL,
    material_name VARCHAR(64) NOT NULL,
    description VARCHAR(1000),
    applicable_intern_types VARCHAR(64) NOT NULL,
    submitter_role VARCHAR(16) NOT NULL,
    required BOOLEAN NOT NULL DEFAULT TRUE,
    require_college_review BOOLEAN NOT NULL DEFAULT TRUE,
    require_paper_check BOOLEAN NOT NULL DEFAULT TRUE,
    allowed_extensions VARCHAR(255) NOT NULL,
    max_file_size BIGINT NOT NULL,
    max_file_count INT NOT NULL DEFAULT 1,
    form_schema TEXT,
    validation_rules TEXT,
    template_path VARCHAR(500),
    deadline_at TIMESTAMP,
    sort_order INT NOT NULL DEFAULT 0,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    is_deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_material_type_code UNIQUE (material_code)
);

CREATE TABLE material_file (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    original_name VARCHAR(255) NOT NULL,
    stored_name VARCHAR(255) NOT NULL,
    mime_type VARCHAR(128) NOT NULL,
    extension VARCHAR(16) NOT NULL,
    size_bytes BIGINT NOT NULL,
    sha256 CHAR(64) NOT NULL,
    storage_path VARCHAR(500) NOT NULL,
    preview_path VARCHAR(500),
    uploader_id BIGINT NOT NULL,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    is_deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_material_file_stored_name UNIQUE (stored_name)
);

CREATE INDEX idx_material_file_sha256 ON material_file (sha256);

CREATE TABLE material_submission (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    batch_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    material_type_id BIGINT NOT NULL,
    content_json TEXT,
    current_version_no INT NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    paper_status VARCHAR(32),
    paper_checked_by BIGINT,
    paper_checked_at TIMESTAMP,
    archive_no VARCHAR(64),
    submitted_at TIMESTAMP,
    archived_at TIMESTAMP,
    rule_snapshot TEXT,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    is_deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_material_submission_business UNIQUE (batch_id, student_id, material_type_id)
);

CREATE INDEX idx_material_submission_status ON material_submission (batch_id, status, material_type_id);
CREATE INDEX idx_material_submission_student ON material_submission (student_id, batch_id);
CREATE UNIQUE INDEX uk_material_submission_archive_no ON material_submission (archive_no);

CREATE TABLE material_version (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    submission_id BIGINT NOT NULL,
    version_no INT NOT NULL,
    content_json TEXT,
    file_snapshot_json TEXT,
    submitter_id BIGINT NOT NULL,
    submitter_role VARCHAR(16) NOT NULL,
    status VARCHAR(32) NOT NULL,
    submitted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    is_deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_material_version UNIQUE (submission_id, version_no)
);

CREATE TABLE material_audit_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    submission_id BIGINT NOT NULL,
    version_no INT NOT NULL,
    auditor_id BIGINT NOT NULL,
    auditor_role VARCHAR(16) NOT NULL,
    action VARCHAR(16) NOT NULL,
    comment_text VARCHAR(2000),
    from_status VARCHAR(32),
    to_status VARCHAR(32),
    audited_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    is_deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0
);

CREATE INDEX idx_material_audit_submission ON material_audit_log (submission_id, version_no, audited_at);

CREATE TABLE paper_check_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    submission_id BIGINT NOT NULL,
    check_result VARCHAR(32) NOT NULL,
    checker_id BIGINT NOT NULL,
    checked_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    correction_note VARCHAR(2000),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    is_deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_paper_check_submission UNIQUE (submission_id, checked_at)
);

CREATE TABLE patrol_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    teacher_id BIGINT NOT NULL,
    student_id BIGINT,
    batch_id BIGINT NOT NULL,
    patrol_at TIMESTAMP NOT NULL,
    patrol_method VARCHAR(16) NOT NULL,
    patrol_place VARCHAR(255),
    student_performance TEXT,
    photo_file_id BIGINT,
    status VARCHAR(16) NOT NULL DEFAULT 'SUBMITTED',
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    is_deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0
);

CREATE INDEX idx_patrol_teacher ON patrol_record (teacher_id, batch_id, patrol_at);

CREATE TABLE dispersed_application (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    batch_id BIGINT NOT NULL,
    unit_name VARCHAR(255) NOT NULL,
    unit_credit_code VARCHAR(64) NOT NULL,
    unit_address VARCHAR(500) NOT NULL,
    position VARCHAR(128) NOT NULL,
    enterprise_mentor VARCHAR(64) NOT NULL,
    mentor_phone VARCHAR(20) NOT NULL,
    parent_consent_file_id BIGINT,
    teacher_status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    college_status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    final_status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    teacher_comment VARCHAR(2000),
    college_comment VARCHAR(2000),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    is_deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_dispersed_application UNIQUE (student_id, batch_id)
);

CREATE TABLE dispersed_letter (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT NOT NULL,
    letter_no VARCHAR(64) NOT NULL,
    generate_mode VARCHAR(16) NOT NULL,
    file_id BIGINT,
    receive_status VARCHAR(16) NOT NULL DEFAULT 'NOT_RECEIVED',
    received_by BIGINT,
    received_at TIMESTAMP,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    is_deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_dispersed_letter_application UNIQUE (application_id),
    CONSTRAINT uk_dispersed_letter_no UNIQUE (letter_no)
);

CREATE TABLE intern_score_detail (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_id BIGINT NOT NULL,
    batch_id BIGINT NOT NULL,
    process_score DECIMAL(5,2) NOT NULL DEFAULT 0,
    material_score DECIMAL(5,2) NOT NULL DEFAULT 0,
    defense_score DECIMAL(5,2) NOT NULL DEFAULT 0,
    total_score DECIMAL(5,2),
    score_level VARCHAR(16),
    input_teacher_id BIGINT NOT NULL,
    college_status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    school_status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    publish_status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    college_comment VARCHAR(2000),
    school_comment VARCHAR(2000),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    is_deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_intern_score_student_batch UNIQUE (student_id, batch_id)
);

CREATE TABLE score_change_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    score_id BIGINT NOT NULL,
    changed_by BIGINT NOT NULL,
    before_data TEXT NOT NULL,
    after_data TEXT NOT NULL,
    change_reason VARCHAR(2000) NOT NULL,
    changed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    is_deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0
);

CREATE INDEX idx_score_change_score ON score_change_log (score_id, changed_at);

CREATE TABLE award_rule (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    batch_id BIGINT NOT NULL,
    award_type VARCHAR(32) NOT NULL,
    condition_json TEXT NOT NULL,
    quota_json TEXT NOT NULL,
    publicity_days INT NOT NULL DEFAULT 5,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    is_deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_award_rule_batch_type UNIQUE (batch_id, award_type)
);

CREATE TABLE award_application (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    award_type VARCHAR(32) NOT NULL,
    applicant_id BIGINT NOT NULL,
    batch_id BIGINT NOT NULL,
    reason TEXT NOT NULL,
    support_file_json TEXT,
    teacher_comment VARCHAR(2000),
    college_rank INT,
    college_status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    school_status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    publicity_status VARCHAR(16) NOT NULL DEFAULT 'NOT_PUBLICIZED',
    final_status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    objection TEXT,
    objection_result VARCHAR(2000),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    is_deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_award_application UNIQUE (award_type, applicant_id, batch_id)
);

CREATE TABLE award_publicity (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    batch_id BIGINT NOT NULL,
    publicity_type VARCHAR(32) NOT NULL,
    title VARCHAR(128) NOT NULL,
    content TEXT NOT NULL,
    start_at TIMESTAMP NOT NULL,
    end_at TIMESTAMP NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'SCHEDULED',
    published_by BIGINT,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT,
    updated_by BIGINT,
    is_deleted SMALLINT NOT NULL DEFAULT 0,
    version INT NOT NULL DEFAULT 0
);

CREATE INDEX idx_award_publicity_batch ON award_publicity (batch_id, status, start_at);
