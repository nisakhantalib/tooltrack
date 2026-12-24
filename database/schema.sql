-- ToolTrack: oilfield tool readiness and maintenance
-- Runs on MySQL 8 and MariaDB 10.6+. The tests and the online demo run it on H2 in MySQL mode.

CREATE TABLE base (
    id     INT AUTO_INCREMENT PRIMARY KEY,
    code   VARCHAR(5)  NOT NULL UNIQUE,
    name   VARCHAR(60) NOT NULL,
    state  VARCHAR(40) NOT NULL
);

CREATE TABLE tool (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    serial_no     VARCHAR(30) NOT NULL UNIQUE,
    tool_type     VARCHAR(60) NOT NULL,
    category      VARCHAR(30) NOT NULL,
    base_id       INT         NOT NULL,
    status        VARCHAR(16) NOT NULL,
    location      VARCHAR(80),
    cert_due      DATE        NOT NULL,
    last_service  DATE,
    CONSTRAINT fk_tool_base FOREIGN KEY (base_id) REFERENCES base (id),
    CONSTRAINT chk_tool_status CHECK (status IN ('AVAILABLE', 'ON_JOB', 'IN_MAINTENANCE', 'IN_TRANSIT'))
);

CREATE TABLE transfer (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    tool_id       INT          NOT NULL,
    from_base_id  INT          NOT NULL,
    to_base_id    INT          NOT NULL,
    status        VARCHAR(12)  NOT NULL,
    requested_by  VARCHAR(60)  NOT NULL,
    requested_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    eta           DATE         NOT NULL,
    shipped_at    TIMESTAMP    NULL,
    received_at   TIMESTAMP    NULL,
    note          VARCHAR(255),
    CONSTRAINT fk_transfer_tool FOREIGN KEY (tool_id) REFERENCES tool (id),
    CONSTRAINT fk_transfer_from FOREIGN KEY (from_base_id) REFERENCES base (id),
    CONSTRAINT fk_transfer_to   FOREIGN KEY (to_base_id) REFERENCES base (id),
    CONSTRAINT chk_transfer_status CHECK (status IN ('REQUESTED', 'SHIPPED', 'RECEIVED', 'CANCELLED'))
);

CREATE TABLE work_order (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    tool_id       INT           NOT NULL,
    type          VARCHAR(20)   NOT NULL,
    title         VARCHAR(120)  NOT NULL,
    description   VARCHAR(1000),
    priority      VARCHAR(10)   NOT NULL,
    status        VARCHAR(12)   NOT NULL DEFAULT 'OPEN',
    assignee      VARCHAR(60),
    due_date      DATE          NOT NULL,
    created_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at  TIMESTAMP     NULL,
    CONSTRAINT fk_work_order_tool FOREIGN KEY (tool_id) REFERENCES tool (id),
    CONSTRAINT chk_work_order_type CHECK (type IN ('POST_JOB_INSPECTION', 'REPAIR', 'CERTIFICATION')),
    CONSTRAINT chk_work_order_priority CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH')),
    CONSTRAINT chk_work_order_status CHECK (status IN ('OPEN', 'IN_PROGRESS', 'DONE', 'CANCELLED'))
);

CREATE TABLE tool_event (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    tool_id      INT           NOT NULL,
    event_time   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    event_type   VARCHAR(20)   NOT NULL,
    description  VARCHAR(255)  NOT NULL,
    actor        VARCHAR(60)   NOT NULL,
    CONSTRAINT fk_event_tool FOREIGN KEY (tool_id) REFERENCES tool (id)
);

CREATE INDEX idx_tool_status ON tool (status);
CREATE INDEX idx_tool_cert_due ON tool (cert_due);
CREATE INDEX idx_transfer_status ON transfer (status);
CREATE INDEX idx_work_order_status ON work_order (status);
CREATE INDEX idx_event_tool ON tool_event (tool_id, event_time);
