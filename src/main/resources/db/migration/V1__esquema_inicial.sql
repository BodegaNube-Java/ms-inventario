CREATE TABLE productos (
    id             UUID           NOT NULL,
    sku            VARCHAR(50)    NOT NULL,
    nombre         VARCHAR(200)   NOT NULL,
    descripcion    TEXT,
    precio         NUMERIC(12, 2) NOT NULL,
    activo         BOOLEAN        NOT NULL,
    creado_en      TIMESTAMP(6)   NOT NULL,
    actualizado_en TIMESTAMP(6)   NOT NULL,
    CONSTRAINT pk_productos PRIMARY KEY (id),
    CONSTRAINT uk_productos_sku UNIQUE (sku)
);

CREATE TABLE stock (
    producto_id         UUID         NOT NULL,
    cantidad_disponible INTEGER      NOT NULL,
    cantidad_reservada  INTEGER      NOT NULL,
    version             BIGINT       NOT NULL,
    actualizado_en      TIMESTAMP(6) NOT NULL,
    CONSTRAINT pk_stock PRIMARY KEY (producto_id),
    CONSTRAINT fk_stock_producto FOREIGN KEY (producto_id) REFERENCES productos (id),
    CONSTRAINT ck_stock_cantidades CHECK (cantidad_disponible >= 0 AND cantidad_reservada >= 0)
);

-- orden_id sin FK: la orden vive en la base de ms-ordenes
CREATE TABLE reservas (
    id             UUID         NOT NULL,
    orden_id       UUID         NOT NULL,
    producto_id    UUID         NOT NULL,
    cantidad       INTEGER      NOT NULL,
    estado         VARCHAR(20)  NOT NULL,
    creado_en      TIMESTAMP(6) NOT NULL,
    actualizado_en TIMESTAMP(6) NOT NULL,
    CONSTRAINT pk_reservas PRIMARY KEY (id),
    CONSTRAINT uk_reserva_orden_producto UNIQUE (orden_id, producto_id),
    CONSTRAINT ck_reservas_estado CHECK (estado IN ('RESERVADA', 'CONFIRMADA', 'LIBERADA'))
);