-- V8: unidad de medida "M" (metros) para bobinas de papel, papel higiénico, film...
-- Ejemplo: "Bobina 2 capas 106 m (6 ud.)" = 6 unidades de 106 M; el coste se compara por metro.
--
-- Los CHECK de V1/V3/V4/V6 se crearon sin nombre explícito; PostgreSQL les puso
-- <tabla>_<columna>_check. Se sustituyen por la lista ampliada (mismo nombre).
-- Solo AMPLÍA los valores permitidos: ninguna fila existente deja de ser válida.

ALTER TABLE articulo DROP CONSTRAINT articulo_unidad_medida_check;
ALTER TABLE articulo ADD CONSTRAINT articulo_unidad_medida_check
  CHECK (unidad_medida IN ('KG', 'G', 'ML', 'L', 'UNID', 'M'));

ALTER TABLE racion DROP CONSTRAINT racion_unidad_medida_check;
ALTER TABLE racion ADD CONSTRAINT racion_unidad_medida_check
  CHECK (unidad_medida IN ('KG', 'G', 'ML', 'L', 'UNID', 'M'));

ALTER TABLE ingrediente DROP CONSTRAINT ingrediente_unidad_medida_check;
ALTER TABLE ingrediente ADD CONSTRAINT ingrediente_unidad_medida_check
  CHECK (unidad_medida IN ('KG', 'G', 'ML', 'L', 'UNID', 'M'));

ALTER TABLE producto DROP CONSTRAINT producto_unidad_base_check;
ALTER TABLE producto ADD CONSTRAINT producto_unidad_base_check
  CHECK (unidad_base IN ('KG', 'L', 'UNID', 'M'));
