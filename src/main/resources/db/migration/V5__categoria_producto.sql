-- V5: categoría (familia) de cada producto, para agrupar las listas en la app.
-- Los productos que ya existen quedan en 'OTROS'; se pueden reclasificar desde el catálogo.
-- ADD COLUMN con DEFAULT constante: instantáneo en PostgreSQL 11+, sin reescribir la tabla.
ALTER TABLE producto
  ADD COLUMN categoria VARCHAR(30) NOT NULL DEFAULT 'OTROS'
      CHECK (categoria IN ('CERVEZAS', 'VINOS', 'LICORES', 'REFRESCOS', 'CAFES', 'LACTEOS',
                           'CARNES', 'PESCADOS', 'FRUTAS_VERDURAS', 'PANADERIA', 'DESPENSA',
                           'PREPARADOS', 'DESECHABLES', 'OTROS'));
