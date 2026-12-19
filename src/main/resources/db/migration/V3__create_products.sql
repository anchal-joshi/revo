-- V3: products and product images

CREATE TABLE products (
                          id              UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
                          seller_id       UUID          NOT NULL REFERENCES users (id),
                          category_id     UUID          NOT NULL REFERENCES categories (id),
                          title           VARCHAR(160)  NOT NULL,
                          description     TEXT          NOT NULL,
                          price           NUMERIC(12,2) NOT NULL,
                          condition       VARCHAR(30)   NOT NULL,
                          district        VARCHAR(100)  NOT NULL,
                          municipality    VARCHAR(120)  NOT NULL,
                          delivery_option VARCHAR(30)   NOT NULL,
                          status          VARCHAR(20)   NOT NULL DEFAULT 'AVAILABLE',
                          sold_to_user_id UUID          REFERENCES users (id),
                          sold_at         TIMESTAMPTZ,
                          removed_at      TIMESTAMPTZ,
                          created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
                          updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),

                          CONSTRAINT chk_products_price CHECK (price >= 0),
                          CONSTRAINT chk_products_condition
                              CHECK (condition IN ('BRAND_NEW', 'LIKE_NEW', 'GOOD', 'USED', 'NEEDS_REPAIR')),
                          CONSTRAINT chk_products_delivery
                              CHECK (delivery_option IN ('BUYER_PICKUP', 'SELLER_DELIVERY', 'BOTH')),
                          CONSTRAINT chk_products_status
                              CHECK (status IN ('AVAILABLE', 'SOLD', 'REMOVED')),
                          CONSTRAINT chk_products_sold_fields CHECK (
                              (status = 'SOLD' AND sold_to_user_id IS NOT NULL AND sold_at IS NOT NULL)
                                  OR (status <> 'SOLD' AND sold_to_user_id IS NULL AND sold_at IS NULL)
                              ),
                          CONSTRAINT chk_products_removed_fields CHECK (
                              (status = 'REMOVED' AND removed_at IS NOT NULL)
                                  OR (status <> 'REMOVED' AND removed_at IS NULL)
                              )
);

CREATE INDEX idx_products_status_created      ON products (status, created_at DESC);
CREATE INDEX idx_products_category_status     ON products (category_id, status, created_at DESC);
CREATE INDEX idx_products_district_status     ON products (district, status, created_at DESC);
CREATE INDEX idx_products_price_status        ON products (price, status);
CREATE INDEX idx_products_seller_created      ON products (seller_id, created_at DESC);

CREATE TABLE product_images (
                                id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
                                product_id    UUID         NOT NULL REFERENCES products (id),
                                image_url     TEXT         NOT NULL,
                                storage_key   VARCHAR(500),
                                display_order INTEGER      NOT NULL DEFAULT 0,
                                created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_product_images_product_order ON product_images (product_id, display_order);