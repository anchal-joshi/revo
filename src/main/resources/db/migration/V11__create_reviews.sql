-- V11: reviews after a completed sale

CREATE TABLE reviews (
                         id          UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
                         product_id  UUID          NOT NULL REFERENCES products (id),
                         reviewer_id UUID          NOT NULL REFERENCES users (id),
                         reviewee_id UUID          NOT NULL REFERENCES users (id),
                         rating      SMALLINT      NOT NULL,
                         comment     VARCHAR(1000),
                         created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),

                         CONSTRAINT chk_reviews_rating CHECK (rating BETWEEN 1 AND 5),
                         CONSTRAINT chk_reviews_not_self CHECK (reviewer_id <> reviewee_id),
                         CONSTRAINT uq_reviews_product_reviewer UNIQUE (product_id, reviewer_id)
);

CREATE INDEX idx_reviews_reviewee_created ON reviews (reviewee_id, created_at DESC);
CREATE INDEX idx_reviews_reviewer_created ON reviews (reviewer_id, created_at DESC);
CREATE INDEX idx_reviews_product_created  ON reviews (product_id, created_at DESC);