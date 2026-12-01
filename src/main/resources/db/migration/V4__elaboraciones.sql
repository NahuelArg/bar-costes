-- V4: elaboraciones (pintxos, platos) y sus ingredientes = escandallo.
--
-- Una elaboración NO es un producto: los productos se compran (tienen artículos y
-- precios); las elaboraciones se preparan a partir de productos. Su coste no se
-- guarda: se calcula al consultarla con los precios vigentes de cada ingrediente.

CREATE TABLE elaboracion (
  id_elaboracion     SERIAL PRIMARY KEY,
  nombre             VARCHAR(100) NOT NULL UNIQUE,
  -- IVA con el que se VENDE (en hostelería, normalmente 10 %). No es el de compra.
  id_tipo_iva_venta  INTEGER NOT NULL REFERENCES tipo_iva(id_tipo_iva),
  -- Precio en carta, IVA incluido. Opcional: sirve para calcular margen y food cost.
  precio_venta       NUMERIC(10,2) CHECK (precio_venta >= 0),
  -- Food cost objetivo en % (p. ej. 30). Opcional: sirve para sugerir precio de venta.
  food_cost_objetivo NUMERIC(5,2) CHECK (food_cost_objetivo > 0 AND food_cost_objetivo <= 100)
);

CREATE TABLE ingrediente (
  id_ingrediente  SERIAL PRIMARY KEY,
  -- ON DELETE CASCADE: si se borra la elaboración, sus ingredientes se borran con ella
  -- (no tienen sentido solos). Con producto NO hay cascade: no se puede borrar un
  -- producto que se usa en una receta.
  id_elaboracion  INTEGER NOT NULL REFERENCES elaboracion(id_elaboracion) ON DELETE CASCADE,
  id_producto     INTEGER NOT NULL REFERENCES producto(id_producto),
  cantidad        NUMERIC(10,3) NOT NULL CHECK (cantidad > 0),
  unidad_medida   VARCHAR(10) NOT NULL
                  CHECK (unidad_medida IN ('KG', 'G', 'ML', 'L', 'UNID')),
  -- Un producto aparece una sola vez por receta (si hay más, se suma la cantidad).
  -- Este índice también cubre "ingredientes de una elaboración".
  UNIQUE (id_elaboracion, id_producto)
);

-- PostgreSQL NO crea índices automáticamente en las claves foráneas. Sin este,
-- comprobar "¿se usa este producto en alguna receta?" recorrería toda la tabla.
CREATE INDEX idx_ingrediente_producto ON ingrediente(id_producto);
