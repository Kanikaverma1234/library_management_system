ALTER TABLE candidates
    ADD CONSTRAINT uq_candidates_id_library UNIQUE (id, library_id);

ALTER TABLE seats
    ADD CONSTRAINT uq_seats_id_library UNIQUE (id, library_id);

CREATE TABLE subscription_plans (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    library_id UUID,
    name VARCHAR(120) NOT NULL,
    duration_days INTEGER NOT NULL,
    price NUMERIC(12, 2) NOT NULL DEFAULT 0,
    description TEXT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_subscription_plans_library FOREIGN KEY (library_id) REFERENCES libraries (id),
    CONSTRAINT ck_subscription_plans_duration CHECK (duration_days > 0),
    CONSTRAINT ck_subscription_plans_price CHECK (price >= 0)
);

CREATE UNIQUE INDEX uq_subscription_plans_global_name
    ON subscription_plans (lower(name))
    WHERE library_id IS NULL;
CREATE UNIQUE INDEX uq_subscription_plans_library_name
    ON subscription_plans (library_id, lower(name))
    WHERE library_id IS NOT NULL;
CREATE INDEX idx_subscription_plans_library_active
    ON subscription_plans (library_id, active);

CREATE TABLE candidate_trials (
    candidate_id UUID PRIMARY KEY,
    library_id UUID NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_candidate_trials_candidate_library
        FOREIGN KEY (candidate_id, library_id) REFERENCES candidates (id, library_id),
    CONSTRAINT ck_candidate_trials_status CHECK (status IN ('ACTIVE', 'EXPIRED')),
    CONSTRAINT ck_candidate_trials_dates CHECK (expires_at > started_at)
);

CREATE INDEX idx_candidate_trials_library_expiry
    ON candidate_trials (library_id, expires_at);

CREATE TABLE candidate_subscriptions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    candidate_id UUID NOT NULL,
    library_id UUID NOT NULL,
    plan_id UUID NOT NULL,
    duration_days INTEGER NOT NULL,
    price_snapshot NUMERIC(12, 2) NOT NULL,
    starts_at TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_candidate_subscriptions_candidate_library
        FOREIGN KEY (candidate_id, library_id) REFERENCES candidates (id, library_id),
    CONSTRAINT fk_candidate_subscriptions_plan FOREIGN KEY (plan_id) REFERENCES subscription_plans (id),
    CONSTRAINT ck_candidate_subscriptions_duration CHECK (duration_days > 0),
    CONSTRAINT ck_candidate_subscriptions_price CHECK (price_snapshot >= 0),
    CONSTRAINT ck_candidate_subscriptions_dates CHECK (expires_at > starts_at),
    CONSTRAINT ck_candidate_subscriptions_status
        CHECK (status IN ('ACTIVE', 'GRACE', 'EXPIRED', 'CANCELLED'))
);

CREATE UNIQUE INDEX uq_candidate_subscriptions_current
    ON candidate_subscriptions (candidate_id)
    WHERE status IN ('ACTIVE', 'GRACE');
CREATE INDEX idx_candidate_subscriptions_library_status
    ON candidate_subscriptions (library_id, status);
CREATE INDEX idx_candidate_subscriptions_candidate_history
    ON candidate_subscriptions (candidate_id, starts_at DESC);
CREATE INDEX idx_candidate_subscriptions_expiry
    ON candidate_subscriptions (expires_at, status);

CREATE TABLE subscription_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    subscription_id UUID NOT NULL,
    event_type VARCHAR(30) NOT NULL,
    previous_expiry TIMESTAMP WITH TIME ZONE,
    new_expiry TIMESTAMP WITH TIME ZONE,
    details TEXT,
    actor_user_id UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_subscription_events_subscription
        FOREIGN KEY (subscription_id) REFERENCES candidate_subscriptions (id),
    CONSTRAINT fk_subscription_events_actor FOREIGN KEY (actor_user_id) REFERENCES users (id),
    CONSTRAINT ck_subscription_events_type
        CHECK (event_type IN ('ACTIVATED', 'RENEWED', 'EXTENDED', 'EXPIRED', 'CANCELLED'))
);

CREATE INDEX idx_subscription_events_subscription_date
    ON subscription_events (subscription_id, created_at DESC);

CREATE TABLE seat_allocations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    library_id UUID NOT NULL,
    candidate_id UUID NOT NULL,
    seat_id UUID NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    allocated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    released_at TIMESTAMP WITH TIME ZONE,
    release_reason VARCHAR(255),
    CONSTRAINT fk_seat_allocations_candidate_library
        FOREIGN KEY (candidate_id, library_id) REFERENCES candidates (id, library_id),
    CONSTRAINT fk_seat_allocations_seat_library
        FOREIGN KEY (seat_id, library_id) REFERENCES seats (id, library_id),
    CONSTRAINT ck_seat_allocations_status CHECK (status IN ('ACTIVE', 'RELEASED')),
    CONSTRAINT ck_seat_allocations_release
        CHECK ((status = 'ACTIVE' AND released_at IS NULL) OR
               (status = 'RELEASED' AND released_at IS NOT NULL))
);

CREATE UNIQUE INDEX uq_seat_allocations_active_seat
    ON seat_allocations (seat_id)
    WHERE status = 'ACTIVE';
CREATE UNIQUE INDEX uq_seat_allocations_active_candidate
    ON seat_allocations (candidate_id)
    WHERE status = 'ACTIVE';
CREATE INDEX idx_seat_allocations_library_history
    ON seat_allocations (library_id, allocated_at DESC);
CREATE INDEX idx_seat_allocations_candidate_history
    ON seat_allocations (candidate_id, allocated_at DESC);

CREATE TABLE attendances (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    library_id UUID NOT NULL,
    candidate_id UUID NOT NULL,
    attendance_date DATE NOT NULL,
    checked_in_at TIMESTAMP WITH TIME ZONE NOT NULL,
    checked_out_at TIMESTAMP WITH TIME ZONE,
    status VARCHAR(20) NOT NULL DEFAULT 'CHECKED_IN',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_attendances_candidate_library
        FOREIGN KEY (candidate_id, library_id) REFERENCES candidates (id, library_id),
    CONSTRAINT ck_attendances_status CHECK (status IN ('CHECKED_IN', 'CHECKED_OUT', 'AUTO_CLOSED')),
    CONSTRAINT ck_attendances_checkout CHECK
        ((status = 'CHECKED_IN' AND checked_out_at IS NULL) OR
         (status IN ('CHECKED_OUT', 'AUTO_CLOSED') AND checked_out_at IS NOT NULL)),
    CONSTRAINT ck_attendances_time_order CHECK
        (checked_out_at IS NULL OR checked_out_at >= checked_in_at)
);

CREATE UNIQUE INDEX uq_attendances_active_checkin
    ON attendances (candidate_id)
    WHERE status = 'CHECKED_IN';
CREATE INDEX idx_attendances_library_date
    ON attendances (library_id, attendance_date DESC);
CREATE INDEX idx_attendances_candidate_date
    ON attendances (candidate_id, attendance_date DESC);
CREATE INDEX idx_attendances_open
    ON attendances (library_id, checked_in_at)
    WHERE status = 'CHECKED_IN';

CREATE TRIGGER trg_subscription_plans_updated_at
    BEFORE UPDATE ON subscription_plans
    FOR EACH ROW EXECUTE FUNCTION update_modified_timestamp();
CREATE TRIGGER trg_candidate_subscriptions_updated_at
    BEFORE UPDATE ON candidate_subscriptions
    FOR EACH ROW EXECUTE FUNCTION update_modified_timestamp();
