-- V10: productos que se COMPRAN por kilo y se GASTAN por unidades (tiras de pollo, croquetas...).
--
-- "De 1 kg salen 25" se escribe una vez por producto y es una MEDIA: se cuenta una bolsa.
-- Con eso, 8 EUR el kilo / 25 = 0,32 EUR cada tira.
-- El producto se sigue midiendo en UNA sola magnitud (KG): compras e inventario no cambian.
--
-- NULL = no se gasta por unidades (lo que había hasta ahora).
-- ADD COLUMN sin DEFAULT es instantáneo: no reescribe la tabla.
ALTER TABLE producto
  ADD COLUMN unidades_por_kilo NUMERIC(12,4)
      CONSTRAINT producto_unidades_por_kilo_check CHECK (unidades_por_kilo > 0);

-- El dato solo tiene sentido en productos medidos en KG.
-- IS NOT DISTINCT FROM y no "=": con unidad_base NULL, "=" daría NULL y un CHECK acepta NULL.
-- El CHECK recorre la tabla para validarse; son cientos de filas, así que no hace falta NOT VALID.
ALTER TABLE producto
  ADD CONSTRAINT producto_unidades_por_kilo_solo_kg_check
      CHECK (unidades_por_kilo IS NULL OR unidad_base IS NOT DISTINCT FROM 'KG');
