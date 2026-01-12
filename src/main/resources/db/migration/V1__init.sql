CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_users_email ON users(email);

CREATE TABLE subscriptions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    plan VARCHAR(20) NOT NULL CHECK (plan IN ('BASIC', 'PREMIUM', 'FAMILY')),
    start_date DATE NOT NULL,
    expiration_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('ACTIVE', 'SUSPENDED', 'CANCELED')),
    renewal_failures INTEGER NOT NULL DEFAULT 0,
    canceled_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_subscriptions_user_id ON subscriptions(user_id);
CREATE INDEX idx_subscriptions_expiration_date ON subscriptions(expiration_date);
CREATE INDEX idx_subscriptions_status ON subscriptions(status);
CREATE INDEX idx_subscriptions_user_status ON subscriptions(user_id, status);

CREATE UNIQUE INDEX idx_subscriptions_one_active_per_user 
ON subscriptions(user_id) 
WHERE status = 'ACTIVE';

CREATE TABLE payment_attempts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    subscription_id UUID NOT NULL REFERENCES subscriptions(id) ON DELETE CASCADE,
    attempt_number INTEGER NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('SUCCESS', 'FAILED')),
    failure_reason TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_payment_attempts_subscription_id ON payment_attempts(subscription_id);
CREATE INDEX idx_payment_attempts_created_at ON payment_attempts(created_at);

CREATE TABLE plan_prices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    plan VARCHAR(20) NOT NULL UNIQUE CHECK (plan IN ('BASIC', 'PREMIUM', 'FAMILY')),
    price DECIMAL(10,2) NOT NULL CHECK (price > 0),
    currency VARCHAR(3) NOT NULL DEFAULT 'BRL',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_plan_prices_plan ON plan_prices(plan);

INSERT INTO plan_prices (plan, price, currency) VALUES
    ('BASIC', 19.90, 'BRL'),
    ('PREMIUM', 39.90, 'BRL'),
    ('FAMILY', 59.90, 'BRL');

INSERT INTO users (id, name, email) VALUES
    ('550e8400-e29b-41d4-a716-446655440001', 'Maria Silva', 'maria.silva@example.com'),
    ('550e8400-e29b-41d4-a716-446655440002', 'João Santos', 'joao.santos@example.com'),
    ('550e8400-e29b-41d4-a716-446655440003', 'Ana Costa', 'ana.costa@example.com'),
    ('550e8400-e29b-41d4-a716-446655440004', 'Pedro Oliveira', 'pedro.oliveira@example.com'),
    ('550e8400-e29b-41d4-a716-446655440005', 'Carla Ferreira', 'carla.ferreira@example.com'),
    ('550e8400-e29b-41d4-a716-446655440006', 'Roberto Alves', 'roberto.alves@example.com'),
    ('550e8400-e29b-41d4-a716-446655440007', 'Juliana Lima', 'juliana.lima@example.com'),
    ('550e8400-e29b-41d4-a716-446655440008', 'Fernando Souza', 'fernando.souza@example.com'),
    ('550e8400-e29b-41d4-a716-446655440009', 'Patricia Rocha', 'patricia.rocha@example.com'),
    ('550e8400-e29b-41d4-a716-446655440010', 'Ricardo Martins', 'ricardo.martins@example.com');

INSERT INTO subscriptions (id, user_id, plan, start_date, expiration_date, status, renewal_failures, canceled_at) VALUES
    ('660e8400-e29b-41d4-a716-446655440001', '550e8400-e29b-41d4-a716-446655440001', 'PREMIUM', CURRENT_DATE - INTERVAL '10 days', CURRENT_DATE + INTERVAL '20 days', 'ACTIVE', 0, NULL),
    ('660e8400-e29b-41d4-a716-446655440002', '550e8400-e29b-41d4-a716-446655440002', 'BASIC', CURRENT_DATE - INTERVAL '60 days', CURRENT_DATE - INTERVAL '30 days', 'CANCELED', 0, CURRENT_DATE - INTERVAL '2 months'),
    ('660e8400-e29b-41d4-a716-446655440003', '550e8400-e29b-41d4-a716-446655440003', 'FAMILY', CURRENT_DATE - INTERVAL '45 days', CURRENT_DATE - INTERVAL '15 days', 'SUSPENDED', 3, NULL),
    ('660e8400-e29b-41d4-a716-446655440004', '550e8400-e29b-41d4-a716-446655440004', 'BASIC', CURRENT_DATE - INTERVAL '30 days', CURRENT_DATE, 'ACTIVE', 0, NULL),
    ('660e8400-e29b-41d4-a716-446655440005', '550e8400-e29b-41d4-a716-446655440005', 'PREMIUM', CURRENT_DATE - INTERVAL '30 days', CURRENT_DATE, 'ACTIVE', 1, NULL),
    ('660e8400-e29b-41d4-a716-446655440006', '550e8400-e29b-41d4-a716-446655440006', 'FAMILY', CURRENT_DATE - INTERVAL '30 days', CURRENT_DATE, 'ACTIVE', 2, NULL),
    ('660e8400-e29b-41d4-a716-446655440007', '550e8400-e29b-41d4-a716-446655440007', 'BASIC', CURRENT_DATE - INTERVAL '5 days', CURRENT_DATE + INTERVAL '25 days', 'ACTIVE', 0, NULL),
    ('660e8400-e29b-41d4-a716-446655440008', '550e8400-e29b-41d4-a716-446655440008', 'PREMIUM', CURRENT_DATE - INTERVAL '20 days', CURRENT_DATE - INTERVAL '5 days', 'CANCELED', 0, CURRENT_DATE - INTERVAL '1 month'),
    ('660e8400-e29b-41d4-a716-446655440009', '550e8400-e29b-41d4-a716-446655440009', 'FAMILY', CURRENT_DATE - INTERVAL '60 days', CURRENT_DATE - INTERVAL '30 days', 'ACTIVE', 0, NULL),
    ('660e8400-e29b-41d4-a716-446655440010', '550e8400-e29b-41d4-a716-446655440010', 'BASIC', CURRENT_DATE - INTERVAL '15 days', CURRENT_DATE + INTERVAL '15 days', 'ACTIVE', 0, NULL),
    ('660e8400-e29b-41d4-a716-446655440011', '550e8400-e29b-41d4-a716-446655440006', 'BASIC', CURRENT_DATE - INTERVAL '30 days', CURRENT_DATE, 'CANCELED', 0, CURRENT_DATE - INTERVAL '1 day'),
    ('660e8400-e29b-41d4-a716-446655440012', '550e8400-e29b-41d4-a716-446655440007', 'PREMIUM', CURRENT_DATE - INTERVAL '30 days', CURRENT_DATE + INTERVAL '1 day', 'CANCELED', 0, CURRENT_DATE),
    ('660e8400-e29b-41d4-a716-446655440013', '550e8400-e29b-41d4-a716-446655440008', 'FAMILY', CURRENT_DATE - INTERVAL '75 days', CURRENT_DATE - INTERVAL '45 days', 'CANCELED', 0, CURRENT_DATE - INTERVAL '45 days'),
    ('660e8400-e29b-41d4-a716-446655440014', '550e8400-e29b-41d4-a716-446655440009', 'BASIC', CURRENT_DATE - INTERVAL '90 days', CURRENT_DATE - INTERVAL '60 days', 'CANCELED', 0, CURRENT_DATE - INTERVAL '2 months');

INSERT INTO payment_attempts (subscription_id, attempt_number, status, failure_reason) VALUES
    ('660e8400-e29b-41d4-a716-446655440005', 1, 'FAILED', 'Cartão recusado'),
    ('660e8400-e29b-41d4-a716-446655440006', 1, 'FAILED', 'Saldo insuficiente'),
    ('660e8400-e29b-41d4-a716-446655440006', 2, 'FAILED', 'Cartão expirado');
