CREATE TABLE IF NOT EXISTS users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(64) NOT NULL,
    password_hash VARCHAR(128) NOT NULL,
    role VARCHAR(20) NOT NULL,
    status TINYINT NOT NULL DEFAULT 1,
    must_change_password TINYINT NOT NULL DEFAULT 0,
    last_login_at DATETIME DEFAULT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username),
    KEY idx_role_status (role, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS teacher_profiles (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    nickname VARCHAR(64) DEFAULT NULL,
    real_name VARCHAR(64) DEFAULT NULL,
    email VARCHAR(128) DEFAULT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_teacher_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS classes (
    id BIGINT NOT NULL AUTO_INCREMENT,
    class_name VARCHAR(100) NOT NULL,
    class_code VARCHAR(32) NOT NULL,
    teacher_id BIGINT NOT NULL,
    status TINYINT NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_class_code (class_code),
    KEY idx_teacher_status (teacher_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS student_profiles (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    class_id BIGINT NOT NULL,
    nickname VARCHAR(64) NOT NULL,
    real_name VARCHAR(64) DEFAULT NULL,
    email VARCHAR(128) DEFAULT NULL,
    rating DECIMAL(10,2) NOT NULL DEFAULT 0,
    completed_sessions INT NOT NULL DEFAULT 0,
    avg_raw_score DECIMAL(6,2) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_student_user (user_id),
    KEY idx_class_rating (class_id, rating),
    KEY idx_rating (rating)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS question_import_batches (
    id BIGINT NOT NULL AUTO_INCREMENT,
    file_name VARCHAR(255) NOT NULL,
    created_by BIGINT NOT NULL,
    success_count INT NOT NULL DEFAULT 0,
    failed_count INT NOT NULL DEFAULT 0,
    failed_detail TEXT,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY idx_import_creator (created_by, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS questions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    question_type VARCHAR(20) NOT NULL,
    chapter_code VARCHAR(20) NOT NULL,
    stem TEXT NOT NULL,
    difficulty_level TINYINT NOT NULL,
    difficulty_theta DECIMAL(6,3) NOT NULL,
    difficulty_weight DECIMAL(6,3) NOT NULL,
    status TINYINT NOT NULL DEFAULT 1,
    created_by BIGINT NOT NULL,
    import_batch_id BIGINT DEFAULT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY idx_pool (status, question_type, chapter_code, difficulty_theta),
    KEY idx_question_batch (import_batch_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS question_options (
    id BIGINT NOT NULL AUTO_INCREMENT,
    question_id BIGINT NOT NULL,
    option_key VARCHAR(10) NOT NULL,
    option_text TEXT NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_question_option (question_id, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS question_answer_keys (
    id BIGINT NOT NULL AUTO_INCREMENT,
    question_id BIGINT NOT NULL,
    answer_value VARCHAR(500) NOT NULL,
    answer_type VARCHAR(20) NOT NULL,
    tolerance DECIMAL(10,4) DEFAULT NULL,
    is_primary TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_answer_key_question (question_id, is_primary)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS quiz_sessions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL,
    total_items INT NOT NULL DEFAULT 20,
    answered_items INT NOT NULL DEFAULT 0,
    raw_total_score DECIMAL(8,2) NOT NULL DEFAULT 0,
    internal_score DECIMAL(8,2) NOT NULL DEFAULT 0,
    rating_before DECIMAL(10,2) NOT NULL,
    rating_after DECIMAL(10,2) DEFAULT NULL,
    rating_delta DECIMAL(8,2) DEFAULT NULL,
    started_at DATETIME NOT NULL,
    finished_at DATETIME DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_student_time (student_id, started_at),
    KEY idx_student_status (student_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS quiz_session_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    session_id BIGINT NOT NULL,
    item_no INT NOT NULL,
    question_id BIGINT NOT NULL,
    question_snapshot TEXT NOT NULL,
    expected_probability DECIMAL(6,4) NOT NULL,
    difficulty_weight DECIMAL(6,3) NOT NULL,
    served_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_session_item_no (session_id, item_no),
    KEY idx_session_item_session (session_id, served_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS answer_records (
    id BIGINT NOT NULL AUTO_INCREMENT,
    session_id BIGINT NOT NULL,
    session_item_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    answer_text VARCHAR(1000) NOT NULL,
    normalized_answer VARCHAR(1000) NOT NULL,
    is_correct TINYINT NOT NULL,
    used_seconds INT NOT NULL,
    time_score DECIMAL(6,2) NOT NULL DEFAULT 0,
    raw_score DECIMAL(6,2) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_session_item (session_item_id),
    KEY idx_answer_session (session_id, id),
    KEY idx_answer_student_time (student_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS rating_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    session_id BIGINT NOT NULL,
    rating_before DECIMAL(10,2) NOT NULL,
    rating_after DECIMAL(10,2) NOT NULL,
    rating_delta DECIMAL(8,2) NOT NULL,
    reason VARCHAR(50) NOT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_rating_session (session_id),
    KEY idx_student_created (student_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS system_configs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    config_key VARCHAR(100) NOT NULL,
    config_value VARCHAR(500) NOT NULL,
    description VARCHAR(500) DEFAULT NULL,
    updated_by BIGINT DEFAULT NULL,
    updated_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_config_key (config_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;

CREATE TABLE IF NOT EXISTS audit_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    operator_id BIGINT NOT NULL,
    operator_role VARCHAR(20) NOT NULL,
    action VARCHAR(100) NOT NULL,
    target_type VARCHAR(50) NOT NULL,
    target_id BIGINT DEFAULT NULL,
    detail TEXT,
    ip VARCHAR(64) DEFAULT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY idx_audit_created (created_at),
    KEY idx_audit_action (action)
) ENGINE=InnoDB DEFAULT CHARSET=utf8;
