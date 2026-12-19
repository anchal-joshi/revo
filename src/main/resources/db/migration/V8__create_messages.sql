-- V8: chat messages

CREATE TABLE messages (
                          id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
                          conversation_id UUID        NOT NULL REFERENCES conversations (id),
                          sender_id       UUID        NOT NULL REFERENCES users (id),
                          content         TEXT        NOT NULL,
                          read_at         TIMESTAMPTZ,
                          created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),

                          CONSTRAINT chk_messages_content_not_blank CHECK (length(btrim(content)) > 0)
);

CREATE INDEX idx_messages_conversation_created ON messages (conversation_id, created_at);
CREATE INDEX idx_messages_sender_created       ON messages (sender_id, created_at DESC);
CREATE INDEX idx_messages_unread               ON messages (conversation_id) WHERE read_at IS NULL;