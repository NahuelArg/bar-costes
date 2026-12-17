-- V7: escandallo de productos compuestos (tortilla, pintxos...).
--
-- 1) Merma propia de un ingrediente EN ESA RECETA (pelar y cocer la patata de la
--    tortilla no pierde lo mismo que la patata de una ensalada).
--    NULL = usar producto.merma_porcentaje, que es lo que se hacía hasta ahora:
--    las recetas existentes no cambian de coste.
--    ADD COLUMN sin DEFAULT (nullable): instantáneo, no reescribe la tabla.
ALTER TABLE ingrediente
  ADD COLUMN merma_porcentaje NUMERIC(12,4)
      CHECK (merma_porcentaje >= 0 AND merma_porcentaje < 100);

-- 2) Rendimiento: cuántas raciones salen de la receta tal como está escrita.
--    Una tortilla de 6 huevos y 1 KG de patata da 8 pinchos -> 8.
--    El coste por ración (y el margen) = coste de la receta / raciones_por_lote.
--    DEFAULT 1 = comportamiento actual (la receta ya describe una ración).
ALTER TABLE elaboracion
  ADD COLUMN raciones_por_lote NUMERIC(12,4) NOT NULL DEFAULT 1
      CHECK (raciones_por_lote > 0);
