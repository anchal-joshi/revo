-- V2: categories and user interests

CREATE TABLE categories (
                            id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
                            name        VARCHAR(100) NOT NULL,
                            description VARCHAR(500),
                            is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
                            created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
                            updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),

                            CONSTRAINT uq_categories_name UNIQUE (name)
);

CREATE TABLE user_interests (
                                id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                                user_id     UUID        NOT NULL REFERENCES users (id),
                                category_id UUID        NOT NULL REFERENCES categories (id),
                                created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),

                                CONSTRAINT uq_user_interests_user_category UNIQUE (user_id, category_id)
);

CREATE INDEX idx_user_interests_category ON user_interests (category_id);

CREATE TABLE custom_interests (
                                  id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
                                  user_id       UUID         NOT NULL REFERENCES users (id),
                                  interest_name VARCHAR(100) NOT NULL,
                                  created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX uq_custom_interests_user_name
    ON custom_interests (user_id, lower(interest_name));

-- Seed categories from the DB design doc
INSERT INTO categories (name, description) VALUES
                                               ('Books & Notes',     'Books, textbooks, novels and study notes'),
                                               ('Clothing',          'Clothes and accessories'),
                                               ('Shoes',             'Footwear'),
                                               ('Electronics',       'Phones, laptops, gadgets and electrical items'),
                                               ('Furniture',         'Tables, chairs, beds and storage'),
                                               ('Home & Living',     'Household goods and kitchenware'),
                                               ('Stationery',        'Pens, notebooks and office supplies'),
                                               ('Sports & Outdoors', 'Sports gear and outdoor equipment'),
                                               ('Other',             'Anything that does not fit elsewhere');