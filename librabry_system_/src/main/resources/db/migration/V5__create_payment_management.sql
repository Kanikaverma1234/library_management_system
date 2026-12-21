CREATE SEQUENCE payment_receipt_seq START WITH 1 INCREMENT BY 1;

ALTER TABLE candidate_subscriptions
    ADD COLUMN amount_paid NUMERIC(12, 2) NOT NULL DEFAULT 0,
    ADD COLUMN amount_refunded NUMERIC(12, 2) NOT NULL DEFAULT 0,
    ADD COLUMN remaining_balance NUMERIC(12, 2) NOT NULL DEFAULT 0,
    ADD COLUMN payment_status VARCHAR(30) NOT NULL DEFAULT 'UNPAID',
    ADD CONSTRAINT ck_candidate_subscriptions_amount_paid CHECK (amount_paid >= 0),
    ADD CONSTRAINT ck_candidate_subscriptions_amount_refunded CHECK (amount_refunded >= 0),
    ADD CONSTRAINT ck_candidate_subscriptions_remaining_balance CHECK (remaining_balance >= 0),
    ADD CONSTRAINT ck_candidate_subscriptions_payment_status
        CHECK (payment_status IN ('UNPAID', 'PARTIALLY_PAID', 'PAID', 'PARTIALLY_REFUNDED', 'REFUNDED')),
    ADD CONSTRAINT uq_candidate_subscriptions_financial_identity UNIQUE (id, candidate_id, library_id);

UPDATE candidate_subscriptions
SET remaining_balance = price_snapshot;

CREATE TABLE payments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    receipt_number VARCHAR(40) NOT NULL UNIQUE,
    idempotency_key VARCHAR(100) NOT NULL UNIQUE,
    library_id UUID NOT NULL,
    candidate_id UUID NOT NULL,
    subscription_id UUID NOT NULL,
    amount NUMERIC(12, 2) NOT NULL,
    payment_method VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'SUCCESS',
    reference VARCHAR(255),
    remarks TEXT,
    received_by UUID NOT NULL,
    received_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    refunded_amount NUMERIC(12, 2) NOT NULL DEFAULT 0,
    CONSTRAINT fk_payments_candidate_library
        FOREIGN KEY (candidate_id, library_id) REFERENCES candidates (id, library_id),
    CONSTRAINT fk_payments_subscription_candidate_library
        FOREIGN KEY (subscription_id, candidate_id, library_id)
        REFERENCES candidate_subscriptions (id, candidate_id, library_id),
    CONSTRAINT fk_payments_received_by FOREIGN KEY (received_by) REFERENCES users (id),
    CONSTRAINT ck_payments_amount CHECK (amount > 0),
    CONSTRAINT ck_payments_refunded_amount CHECK (refunded_amount >= 0 AND refunded_amount <= amount),
    CONSTRAINT ck_payments_method CHECK (payment_method IN ('CASH', 'UPI', 'BANK_TRANSFER', 'ONLINE')),
    CONSTRAINT ck_payments_status CHECK (status IN ('SUCCESS', 'PARTIALLY_REFUNDED', 'REFUNDED'))
);

CREATE INDEX idx_payments_library_received_at ON payments (library_id, received_at DESC);
CREATE INDEX idx_payments_candidate_received_at ON payments (candidate_id, received_at DESC);
CREATE INDEX idx_payments_subscription_received_at ON payments (subscription_id, received_at DESC);
CREATE INDEX idx_payments_library_method_status ON payments (library_id, payment_method, status);

CREATE TABLE payment_refunds (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_id UUID NOT NULL,
    amount NUMERIC(12, 2) NOT NULL,
    reason VARCHAR(1000) NOT NULL,
    reference VARCHAR(255),
    processed_by UUID NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_payment_refunds_payment FOREIGN KEY (payment_id) REFERENCES payments (id),
    CONSTRAINT fk_payment_refunds_processed_by FOREIGN KEY (processed_by) REFERENCES users (id),
    CONSTRAINT ck_payment_refunds_amount CHECK (amount > 0)
);

CREATE INDEX idx_payment_refunds_payment_processed_at ON payment_refunds (payment_id, processed_at DESC);

CREATE FUNCTION prevent_payment_refund_mutation() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'Payment refund records are immutable';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_payment_refunds_immutable
    BEFORE UPDATE OR DELETE ON payment_refunds
    FOR EACH ROW EXECUTE FUNCTION prevent_payment_refund_mutation();
