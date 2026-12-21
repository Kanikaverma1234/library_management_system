ALTER TABLE audit_logs
    ADD COLUMN ip_address VARCHAR(64);

CREATE INDEX idx_audit_entity_created_at
    ON audit_logs (entity_type, entity_id, created_at DESC);

CREATE TABLE notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    library_id UUID,
    type VARCHAR(40) NOT NULL,
    channel VARCHAR(20) NOT NULL,
    title VARCHAR(200) NOT NULL,
    message TEXT NOT NULL,
    delivery_status VARCHAR(20) NOT NULL DEFAULT 'DELIVERED',
    deduplication_key VARCHAR(255) UNIQUE,
    read_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_notifications_library FOREIGN KEY (library_id) REFERENCES libraries (id),
    CONSTRAINT ck_notifications_type CHECK (type IN (
        'SUBSCRIPTION_EXPIRING', 'SUBSCRIPTION_EXPIRED', 'PAYMENT_RECEIVED',
        'PAYMENT_FAILED', 'PAYMENT_REFUNDED', 'TRIAL_ENDING',
        'SEAT_ALLOCATION', 'GENERAL_ANNOUNCEMENT'
    )),
    CONSTRAINT ck_notifications_channel CHECK (channel IN ('IN_APP', 'EMAIL')),
    CONSTRAINT ck_notifications_delivery_status CHECK (delivery_status IN ('PENDING', 'DELIVERED', 'FAILED'))
);

CREATE INDEX idx_notifications_user_created
    ON notifications (user_id, created_at DESC);
CREATE INDEX idx_notifications_user_unread
    ON notifications (user_id, created_at DESC)
    WHERE channel = 'IN_APP' AND read_at IS NULL;
CREATE INDEX idx_notifications_library_type
    ON notifications (library_id, type, created_at DESC);

CREATE TABLE notification_preferences (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    type VARCHAR(40) NOT NULL,
    in_app_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    email_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notification_preferences_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT uq_notification_preferences_user_type UNIQUE (user_id, type),
    CONSTRAINT ck_notification_preferences_type CHECK (type IN (
        'SUBSCRIPTION_EXPIRING', 'SUBSCRIPTION_EXPIRED', 'PAYMENT_RECEIVED',
        'PAYMENT_FAILED', 'PAYMENT_REFUNDED', 'TRIAL_ENDING',
        'SEAT_ALLOCATION', 'GENERAL_ANNOUNCEMENT'
    ))
);

CREATE TRIGGER trg_notification_preferences_updated_at
    BEFORE UPDATE ON notification_preferences
    FOR EACH ROW EXECUTE FUNCTION update_modified_timestamp();
