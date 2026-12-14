-- Datos de contacto del cliente y solicitudes de servicio (specs/003-service-requests).

-- Nulos en la base: las cuentas existentes no los tienen. Se exigen al registrarse y al enviar
-- una solicitud (FR-002, FR-006).
ALTER TABLE users
    ADD COLUMN phone VARCHAR(30) NULL,
    ADD COLUMN zone VARCHAR(100) NULL,
    ADD COLUMN address TEXT NULL;

CREATE TABLE service_requests (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    -- Sin cascada: borrar una cuenta no debe borrar el historial de una tienda real.
    requester_id UUID NOT NULL REFERENCES users(id),
    status VARCHAR(20) NOT NULL
        CHECK (status IN ('new', 'accepted', 'rejected', 'completed', 'cancelled')),
    -- Nombres de los servicios copiados al enviar (FR-009).
    services JSONB NOT NULL,
    message TEXT NOT NULL,
    preferred_date DATE NULL,
    requester_name VARCHAR(100) NOT NULL,
    requester_phone VARCHAR(30) NOT NULL,
    requester_zone VARCHAR(100) NOT NULL,
    requester_address TEXT NULL,
    rejection_reason TEXT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    responded_at TIMESTAMP WITH TIME ZONE NULL,
    completed_at TIMESTAMP WITH TIME ZONE NULL,
    version INT NOT NULL DEFAULT 0,
    CHECK (status <> 'rejected' OR rejection_reason IS NOT NULL)
);

-- Una sola solicitud nueva por cliente y tienda (FR-008).
CREATE UNIQUE INDEX uq_service_request_open
    ON service_requests(business_id, requester_id) WHERE status = 'new';

CREATE INDEX idx_service_requests_business ON service_requests(business_id, status, created_at DESC);
CREATE INDEX idx_service_requests_requester ON service_requests(requester_id, created_at DESC);
