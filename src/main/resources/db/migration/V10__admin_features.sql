-- V10: admin features

ALTER TABLE users
    ADD COLUMN status_reason     VARCHAR(500),
    ADD COLUMN status_changed_at TIMESTAMPTZ,
    ADD COLUMN status_changed_by UUID REFERENCES users (id);

ALTER TABLE notifications DROP CONSTRAINT chk_notifications_type;
ALTER TABLE notifications ADD CONSTRAINT chk_notifications_type
    CHECK (type IN ('PURCHASE_REQUEST_RECEIVED', 'BUYER_SELECTED', 'REQUEST_REJECTED',
                    'SELECTION_RELEASED', 'PRODUCT_SOLD', 'NEW_MESSAGE',
                    'REPORT_STATUS_UPDATED', 'LISTING_REMOVED'));