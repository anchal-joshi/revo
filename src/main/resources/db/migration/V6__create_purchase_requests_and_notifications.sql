-- V6: purchase requests and notifications

CREATE TABLE purchase_requests (
                                   id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                                   product_id      UUID        NOT NULL REFERENCES products (id),
                                   buyer_id        UUID        NOT NULL REFERENCES users (id),
                                   delivery_choice VARCHAR(30) NOT NULL,
                                   status          VARCHAR(30) NOT NULL DEFAULT 'PENDING',
                                   selected_at     TIMESTAMPTZ,
                                   closed_at       TIMESTAMPTZ,
                                   created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
                                   updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),

                                   CONSTRAINT chk_purchase_requests_delivery
                                       CHECK (delivery_choice IN ('BUYER_PICKUP', 'SELLER_DELIVERY')),
                                   CONSTRAINT chk_purchase_requests_status
                                       CHECK (status IN ('PENDING', 'SELECTED', 'REJECTED', 'CANCELLED',
                                                         'RELEASED', 'COMPLETED', 'CLOSED_SOLD'))
);

-- A buyer can have only one active request for a given product.
CREATE UNIQUE INDEX uq_active_request_buyer_product
    ON purchase_requests (product_id, buyer_id)
    WHERE status IN ('PENDING', 'SELECTED');

-- Only one selected applicant can exist for a product at a time.
CREATE UNIQUE INDEX uq_one_selected_request_per_product
    ON purchase_requests (product_id)
    WHERE status = 'SELECTED';

CREATE INDEX idx_purchase_requests_product_status_created
    ON purchase_requests (product_id, status, created_at);
CREATE INDEX idx_purchase_requests_buyer_created
    ON purchase_requests (buyer_id, created_at DESC);
CREATE INDEX idx_purchase_requests_status_created
    ON purchase_requests (status, created_at DESC);

CREATE TABLE notifications (
                               id                 UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
                               user_id            UUID         NOT NULL REFERENCES users (id),
                               type               VARCHAR(50)  NOT NULL,
                               message            VARCHAR(500) NOT NULL,
                               related_product_id UUID         REFERENCES products (id),
                               related_request_id UUID         REFERENCES purchase_requests (id),
                               is_read            BOOLEAN      NOT NULL DEFAULT FALSE,
                               created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
                               read_at            TIMESTAMPTZ,

                               CONSTRAINT chk_notifications_type
                                   CHECK (type IN ('PURCHASE_REQUEST_RECEIVED', 'BUYER_SELECTED', 'REQUEST_REJECTED',
                                                   'SELECTION_RELEASED', 'PRODUCT_SOLD', 'NEW_MESSAGE',
                                                   'REPORT_STATUS_UPDATED'))
);

CREATE INDEX idx_notifications_user_read_created ON notifications (user_id, is_read, created_at DESC);
CREATE INDEX idx_notifications_user_created      ON notifications (user_id, created_at DESC);