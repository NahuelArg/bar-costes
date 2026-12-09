-- V6: precisión estándar NUMERIC(12,4) y unidad base de cada producto.
--
-- 1) NUMERIC(12,4) en cantidades, mermas y dinero.
--    precio.importe NUMERIC(10,2) se queda corto en cuanto el precio salga de un
--    albarán: 3 cajas por 100,00 EUR son 33,3333 EUR por caja.
--    ALTER COLUMN ... TYPE reescribe la tabla con un bloqueo exclusivo (ACCESS EXCLUSIVE).
--    Es aceptable aquí porque son tablas de decenas o cientos de filas. Ampliar
--    precisión y escala nunca pierde datos: 110.00 pasa a 110.0000.
--    Los CHECK existentes (>= 0, < 100...) se conservan tal cual.
ALTER TABLE articulo    ALTER COLUMN contenido_por_unidad TYPE NUMERIC(12,4);
ALTER TABLE precio      ALTER COLUMN importe              TYPE NUMERIC(12,4);
ALTER TABLE producto    ALTER COLUMN merma_porcentaje     TYPE NUMERIC(12,4);
ALTER TABLE racion      ALTER COLUMN cantidad             TYPE NUMERIC(12,4);
ALTER TABLE ingrediente ALTER COLUMN cantidad             TYPE NUMERIC(12,4);
ALTER TABLE elaboracion ALTER COLUMN precio_venta         TYPE NUMERIC(12,4);
ALTER TABLE elaboracion ALTER COLUMN food_cost_objetivo   TYPE NUMERIC(12,4);

-- 2) Unidad base del producto: KG, L o UNID.
--    Hasta ahora se deducía de cada artículo, ración o ingrediente por separado, así que
--    nada impedía tener la cerveza en L en un artículo y en KG en otro. El inventario
--    semanal suma compras y conteos por producto: necesita UNA sola unidad.
--
--    NULL = el producto aún no tiene artículos, raciones ni ingredientes. La fija el
--    primero que se cree (ver Producto.adoptarUnidad) y a partir de ahí no admite otra.
ALTER TABLE producto ADD COLUMN unidad_base VARCHAR(4)
  CHECK (unidad_base IN ('KG', 'L', 'UNID'));

-- Relleno de los datos existentes (backfill). Orden de preferencia: el primer artículo
-- (es lo que se compra), si no hay, la primera ración, y si no, el primer ingrediente.
-- Si un producto tuviera unidades mezcladas, se queda con la del primero: la consulta
-- de comprobación está en la descripción del PR.
UPDATE producto p
SET unidad_base = sub.base
FROM (
  SELECT DISTINCT ON (id_producto)
         id_producto,
         CASE unidad_medida WHEN 'G' THEN 'KG' WHEN 'ML' THEN 'L' ELSE unidad_medida END AS base
  FROM (
    SELECT id_producto, 1 AS prioridad, id_articulo AS orden, unidad_medida FROM articulo
    UNION ALL
    SELECT id_producto, 2, id_racion, unidad_medida FROM racion
    UNION ALL
    SELECT id_producto, 3, id_ingrediente, unidad_medida FROM ingrediente
  ) usos
  ORDER BY id_producto, prioridad, orden
) sub
WHERE sub.id_producto = p.id_producto;
