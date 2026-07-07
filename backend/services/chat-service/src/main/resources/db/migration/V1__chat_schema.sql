-- chat-service: one conversation per (ad, buyer), its messages, and each side's read state.

CREATE TABLE conversations (
    id                      UUID PRIMARY KEY,
    ad_id                   UUID          NOT NULL,
    buyer_id                UUID          NOT NULL,
    -- Whoever posted the ad. For a dealer's ad, store_id is set and the buyer sees the store's name.
    seller_id               UUID          NOT NULL,
    store_id                UUID,
    -- The ad as it was when the buyer asked; the ad page shows its current state.
    ad_title                VARCHAR(160)  NOT NULL,
    ad_slug                 VARCHAR(200)  NOT NULL,
    ad_image_url            VARCHAR(500),
    ad_price                NUMERIC(14, 2),
    ad_currency             VARCHAR(3),
    buyer_name              VARCHAR(80)   NOT NULL,
    seller_name             VARCHAR(80)   NOT NULL,
    -- Messages are numbered 1, 2, 3... per conversation under a row lock, so the order is exact
    -- (timestamps and UUIDv7s can tie within a millisecond).
    last_seq                BIGINT        NOT NULL DEFAULT 0,
    last_message_at         TIMESTAMPTZ   NOT NULL,
    last_message_preview    VARCHAR(140),
    last_message_sender_id  UUID,
    -- How far each side has read, and how many of the other side's messages are after that.
    buyer_read_seq          BIGINT        NOT NULL DEFAULT 0,
    seller_read_seq         BIGINT        NOT NULL DEFAULT 0,
    buyer_unread            INT           NOT NULL DEFAULT 0,
    seller_unread           INT           NOT NULL DEFAULT 0,
    created_at              TIMESTAMPTZ   NOT NULL,
    updated_at              TIMESTAMPTZ   NOT NULL,
    version                 BIGINT        NOT NULL DEFAULT 0,

    CONSTRAINT uq_conversations_ad_buyer UNIQUE (ad_id, buyer_id),
    CONSTRAINT chk_conversations_two_people CHECK (buyer_id <> seller_id)
);

-- Inboxes, newest activity first (keyset paging on last_message_at, id).
CREATE INDEX ix_conversations_buyer ON conversations (buyer_id, last_message_at DESC, id DESC);
CREATE INDEX ix_conversations_seller ON conversations (seller_id, last_message_at DESC, id DESC);

CREATE TABLE messages (
    id                 UUID PRIMARY KEY,
    conversation_id    UUID           NOT NULL REFERENCES conversations (id) ON DELETE CASCADE,
    seq                BIGINT         NOT NULL,
    sender_id          UUID           NOT NULL,
    -- Chosen by the sender's device. Sending again with the same value (a retry after a
    -- timeout) returns the original message instead of posting it twice.
    client_message_id  UUID           NOT NULL,
    body               VARCHAR(2000)  NOT NULL,
    sent_at            TIMESTAMPTZ    NOT NULL,

    CONSTRAINT uq_messages_seq UNIQUE (conversation_id, seq),
    CONSTRAINT uq_messages_client_id UNIQUE (sender_id, client_message_id)
);
