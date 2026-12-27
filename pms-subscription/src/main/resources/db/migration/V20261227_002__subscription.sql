-- Plans, one subscription per hotel, reminders already sent, and what operators did.
CREATE TABLE subscription_plan (
    id            uuid PRIMARY KEY,
    code          varchar(30)   NOT NULL UNIQUE,
    name          varchar(100)  NOT NULL,
    monthly_price numeric(12,2) NOT NULL DEFAULT 0 CHECK (monthly_price >= 0),
    currency      varchar(3)    NOT NULL DEFAULT 'RWF',
    trial_days    integer       NOT NULL DEFAULT 14 CHECK (trial_days >= 0),
    active        boolean       NOT NULL DEFAULT true
);

CREATE TABLE subscription (
    id           uuid PRIMARY KEY,
    hotel_id     uuid         NOT NULL UNIQUE REFERENCES hotels (id),
    plan_id      uuid         NOT NULL REFERENCES subscription_plan (id),
    status       varchar(20)  NOT NULL CHECK (status IN ('TRIAL','ACTIVE','PAST_DUE','READ_ONLY','SUSPENDED','CANCELLED')),
    complimentary boolean     NOT NULL DEFAULT false,
    ever_paid    boolean      NOT NULL DEFAULT false,
    period_end   date         NOT NULL,
    created_at   timestamptz  NOT NULL,
    updated_at   timestamptz  NOT NULL
);
CREATE INDEX idx_subscription_status ON subscription (status);

CREATE TABLE subscription_reminder (
    id              uuid PRIMARY KEY,
    subscription_id uuid         NOT NULL REFERENCES subscription (id) ON DELETE CASCADE,
    reminder_key    varchar(60)  NOT NULL,
    sent_at         timestamptz  NOT NULL,
    CONSTRAINT uk_subscription_reminder UNIQUE (subscription_id, reminder_key)
);

CREATE TABLE operator_audit (
    id            uuid PRIMARY KEY,
    operator_name varchar(100) NOT NULL,
    action        varchar(60)  NOT NULL,
    hotel_id      uuid,
    detail        varchar(500),
    created_at    timestamptz  NOT NULL
);
CREATE INDEX idx_operator_audit_hotel ON operator_audit (hotel_id, created_at DESC);

-- The plan every new hotel starts on. The price is set by an operator (PUT /api/v1/pms/platform/plans/STANDARD);
-- 0 means "not announced yet".
INSERT INTO subscription_plan (id, code, name, monthly_price, currency, trial_days, active)
VALUES (gen_random_uuid(), 'STANDARD', 'Standard', 0, 'RWF', 14, true)
ON CONFLICT (code) DO NOTHING;

-- Hotels that exist today keep working: a free ("complimentary") active subscription each.
INSERT INTO subscription (id, hotel_id, plan_id, status, complimentary, ever_paid, period_end, created_at, updated_at)
SELECT gen_random_uuid(), h.id, p.id, 'ACTIVE', true, false, current_date + 365, now(), now()
FROM hotels h CROSS JOIN subscription_plan p
WHERE p.code = 'STANDARD'
  AND NOT EXISTS (SELECT 1 FROM subscription s WHERE s.hotel_id = h.id);
