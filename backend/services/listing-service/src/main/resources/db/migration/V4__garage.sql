-- My Garage: vehicles people own (not for sale), so MarketWave can tell them what each is
-- worth, using search-service's estimates from comparable live ads.
CREATE TABLE garage_vehicles (
    id                UUID PRIMARY KEY,
    owner_id          UUID         NOT NULL,
    brand_id          INT          NOT NULL REFERENCES brands (id),
    model_id          INT          NOT NULL REFERENCES vehicle_models (id),
    manufacture_year  INT          NOT NULL,
    mileage_km        INT,
    fuel_type         VARCHAR(20),
    transmission      VARCHAR(20),
    condition         VARCHAR(20),
    nickname          VARCHAR(60),
    country           VARCHAR(2)   NOT NULL,
    created_at        TIMESTAMPTZ  NOT NULL,
    updated_at        TIMESTAMPTZ  NOT NULL,
    version           BIGINT       NOT NULL DEFAULT 0,

    CONSTRAINT chk_garage_vehicles_year CHECK (manufacture_year BETWEEN 1950 AND 2100),
    CONSTRAINT chk_garage_vehicles_mileage CHECK (mileage_km IS NULL OR mileage_km >= 0)
);

CREATE INDEX ix_garage_vehicles_owner ON garage_vehicles (owner_id, created_at);
