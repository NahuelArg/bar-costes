-- V3: raciones (caña, zurito...) y merma estimada por producto.
--
-- Regla de oro de Flyway: NUNCA se edita una migración ya aplicada (V1, V2).
-- Flyway guarda un checksum de cada archivo; si cambia, la aplicación no arranca.
-- Los cambios de esquema siempre van en una migración nueva.

-- Merma estimada: % del contenido que se pierde sin venderse
-- (espuma, derrames, vasos que rebosan, limpieza de línea, resto del barril).
-- ADD COLUMN con DEFAULT constante es instantáneo en PostgreSQL 11+: no reescribe
-- la tabla ni la bloquea, así que es seguro aunque haya muchos productos.
-- Los productos existentes quedan con merma 0.
ALTER TABLE producto
  ADD COLUMN merma_porcentaje NUMERIC(5,2) NOT NULL DEFAULT 0
      CHECK (merma_porcentaje >= 0 AND merma_porcentaje < 100);

-- Raciones en que se vende un producto: "Caña" 500 ML, "Zurito" 350 ML...
CREATE TABLE racion (
  id_racion     SERIAL PRIMARY KEY,
  id_producto   INTEGER NOT NULL REFERENCES producto(id_producto),
  nombre        VARCHAR(30) NOT NULL,
  cantidad      NUMERIC(10,3) NOT NULL CHECK (cantidad > 0),
  unidad_medida VARCHAR(10) NOT NULL
                CHECK (unidad_medida IN ('KG', 'G', 'ML', 'L', 'UNID')),
  -- Un producto no puede tener dos raciones con el mismo nombre.
  -- Este índice único también sirve para buscar las raciones de un producto
  -- (id_producto es su primera columna), así que no hace falta otro índice.
  UNIQUE (id_producto, nombre)
);
