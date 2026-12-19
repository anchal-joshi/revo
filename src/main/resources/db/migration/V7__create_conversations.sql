-- V7: conversations (one per selected purchase request)

CREATE TABLE conversations (
                               id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                               purchase_request_id UUID        NOT NULL REFERENCES purchase_requests (id),
                               status              VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
                               created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
                               updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),

                               CONSTRAINT uq_conversations_purchase_request UNIQUE (purchase_request_id),
                               CONSTRAINT chk_conversations_status CHECK (status IN ('ACTIVE', 'READ_ONLY'))
);