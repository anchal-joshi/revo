-- V5: cart items (a personal collection, not a reservation)

CREATE TABLE cart_items (
                            id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                            user_id     UUID        NOT NULL REFERENCES users (id),
                            product_id  UUID        NOT NULL REFERENCES products (id),
                            created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),

                            CONSTRAINT uq_cart_items_user_product UNIQUE (user_id, product_id)
);

CREATE INDEX idx_cart_items_user_created ON cart_items (user_id, created_at DESC);