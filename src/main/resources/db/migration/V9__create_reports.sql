-- V9: listing reports and moderation

CREATE TABLE reports (
                         id          UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
                         reporter_id UUID          NOT NULL REFERENCES users (id),
                         product_id  UUID          NOT NULL REFERENCES products (id),
                         reason      VARCHAR(40)   NOT NULL,
                         description VARCHAR(1000),
                         status      VARCHAR(20)   NOT NULL DEFAULT 'PENDING',
                         reviewed_by UUID          REFERENCES users (id),
                         reviewed_at TIMESTAMPTZ,
                         admin_note  VARCHAR(1000),
                         created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
                         updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),

                         CONSTRAINT chk_reports_reason CHECK (reason IN (
                                                                         'FAKE_OR_MISLEADING', 'INAPPROPRIATE_CONTENT', 'INCORRECT_PRICE',
                                                                         'DUPLICATE_LISTING', 'SUSPICIOUS_LISTING', 'PROHIBITED_ITEM', 'OTHER')),
                         CONSTRAINT chk_reports_status CHECK (status IN ('PENDING', 'RESOLVED', 'DISMISSED')),
                         CONSTRAINT chk_reports_review_fields CHECK (
                             (status = 'PENDING' AND reviewed_by IS NULL AND reviewed_at IS NULL)
                                 OR (status <> 'PENDING' AND reviewed_by IS NOT NULL AND reviewed_at IS NOT NULL)
                             )
);

-- A user can have only one pending report per listing.
CREATE UNIQUE INDEX uq_pending_reporter_product
    ON reports (reporter_id, product_id)
    WHERE status = 'PENDING';

CREATE INDEX idx_reports_status_created  ON reports (status, created_at DESC);
CREATE INDEX idx_reports_product_created ON reports (product_id, created_at DESC);