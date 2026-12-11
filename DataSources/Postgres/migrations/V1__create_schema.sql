-- Catalog schema. The rules behind it are in docs/data-rules.md.
-- Constraints here cover one row or one key. Rules that span rows (for example "an OEM SKU
-- fits only vehicles of its own make") are checked by the validation test.

CREATE TABLE brand (
    id   bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name text   NOT NULL UNIQUE,
    type text   NOT NULL CHECK (type IN ('OEM', 'AFTERMARKET'))
);

-- The makes a brand covers (B3). An OEM brand covers the makes it builds parts for.
CREATE TABLE brand_make (
    brand_id bigint NOT NULL REFERENCES brand (id),
    make     text   NOT NULL,
    PRIMARY KEY (brand_id, make)
);

-- Two levels now (group and leaf); parent_id and depth allow more.
CREATE TABLE category (
    id        bigint   GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    parent_id bigint   REFERENCES category (id),
    path      text     NOT NULL UNIQUE,
    name      text     NOT NULL,
    depth     smallint NOT NULL CHECK (depth >= 1),
    is_leaf   boolean  NOT NULL
);

-- One row for each year and engine of a generation.
CREATE TABLE vehicle (
    id         bigint   GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    make       text     NOT NULL,
    model      text     NOT NULL,
    generation text     NOT NULL,
    year       smallint NOT NULL,
    engine     text     NOT NULL,
    UNIQUE (make, model, generation, year, engine)
);
CREATE INDEX vehicle_make_model_year_idx ON vehicle (make, model, year);

CREATE TABLE sku (
    id          bigint        GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    sku_code    text          NOT NULL UNIQUE,
    name        text          NOT NULL,
    description text          NOT NULL,
    brand_id    bigint        NOT NULL REFERENCES brand (id),
    category_id bigint        NOT NULL REFERENCES category (id),
    price       numeric(10,2) NOT NULL CHECK (price > 0),
    status      text          NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'DISCONTINUED')),
    -- Fits any vehicle and has no fitment rows (S4).
    universal   boolean       NOT NULL DEFAULT false,
    -- Part-specific attributes, such as thread size or position (S6).
    attributes  jsonb         NOT NULL DEFAULT '{}',
    -- SKUs with the same value can replace each other: one OEM SKU and its aftermarket
    -- alternatives (IG1). There is no group table; the number is only a key.
    interchange_group_id bigint NOT NULL
);
CREATE INDEX sku_brand_idx    ON sku (brand_id);
CREATE INDEX sku_category_idx ON sku (category_id);
CREATE INDEX sku_interchange_group_idx ON sku (interchange_group_id);

-- The expanded fitment scopes: one row for each SKU and vehicle it fits.
CREATE TABLE fitment (
    sku_id     bigint NOT NULL REFERENCES sku (id),
    vehicle_id bigint NOT NULL REFERENCES vehicle (id),
    PRIMARY KEY (sku_id, vehicle_id)
);
-- The reverse lookup: which SKUs fit this vehicle.
CREATE INDEX fitment_vehicle_idx ON fitment (vehicle_id, sku_id);

-- Live stock, one row for each SKU. "here" is the single store. The warehouse count is read
-- on demand (the "check warehouse inventory" action). It is kept out of sku because it is
-- the data that changes.
CREATE TABLE inventory (
    sku_id    bigint  PRIMARY KEY REFERENCES sku (id),
    on_hand   integer NOT NULL CHECK (on_hand >= 0),
    warehouse integer NOT NULL CHECK (warehouse >= 0)
);
