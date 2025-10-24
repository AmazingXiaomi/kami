DROP TABLE IF EXISTS card_use_log;
DROP TABLE IF EXISTS card_ip;
DROP TABLE IF EXISTS card_device;
DROP TABLE IF EXISTS card_key;
DROP TABLE IF EXISTS project_type;

CREATE TABLE project_type (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(128) NOT NULL,
    description VARCHAR(512),
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_project_type_code (code)
);

CREATE TABLE card_key (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    project_type_id BIGINT NOT NULL,
    card_token VARCHAR(128) NOT NULL,
    card_type VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    status_changed_at TIMESTAMP NULL,
    status_reason VARCHAR(255),
    issued_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    activated_at TIMESTAMP NULL,
    expires_at TIMESTAMP NULL,
    revoked_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_card_key_project_type FOREIGN KEY (project_type_id) REFERENCES project_type(id),
    UNIQUE KEY uk_card_key_token (card_token)
);

CREATE INDEX idx_card_key_project_type ON card_key(project_type_id);
CREATE INDEX idx_card_key_status ON card_key(status);

CREATE TABLE card_device (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    card_id BIGINT NOT NULL,
    device_identifier VARCHAR(128) NOT NULL,
    device_fingerprint VARCHAR(128),
    is_trusted TINYINT(1) NOT NULL DEFAULT 0,
    registered_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_verified_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_card_device_card FOREIGN KEY (card_id) REFERENCES card_key(id) ON DELETE CASCADE,
    CONSTRAINT uk_card_device UNIQUE (card_id, device_identifier)
);

CREATE INDEX idx_card_device_card ON card_device(card_id);

CREATE TABLE card_ip (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    card_id BIGINT NOT NULL,
    ip_address VARCHAR(45) NOT NULL,
    is_trusted TINYINT(1) NOT NULL DEFAULT 0,
    first_seen_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_seen_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_card_ip_card FOREIGN KEY (card_id) REFERENCES card_key(id) ON DELETE CASCADE,
    CONSTRAINT uk_card_ip UNIQUE (card_id, ip_address)
);

CREATE INDEX idx_card_ip_card ON card_ip(card_id);
CREATE INDEX idx_card_ip_trusted ON card_ip(card_id, is_trusted);

CREATE TABLE card_use_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    card_id BIGINT NOT NULL,
    project_type_id BIGINT NOT NULL,
    card_device_id BIGINT NULL,
    ip_address VARCHAR(45),
    outcome VARCHAR(32) NOT NULL,
    result_code VARCHAR(64),
    result_message VARCHAR(255),
    amount DECIMAL(19,4),
    currency VARCHAR(3),
    occurred_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_card_use_log_card FOREIGN KEY (card_id) REFERENCES card_key(id) ON DELETE CASCADE,
    CONSTRAINT fk_card_use_log_project_type FOREIGN KEY (project_type_id) REFERENCES project_type(id),
    CONSTRAINT fk_card_use_log_device FOREIGN KEY (card_device_id) REFERENCES card_device(id)
);

CREATE INDEX idx_card_use_log_card_time ON card_use_log(card_id, occurred_at);
CREATE INDEX idx_card_use_log_project_time ON card_use_log(project_type_id, occurred_at);
CREATE INDEX idx_card_use_log_outcome ON card_use_log(outcome);
