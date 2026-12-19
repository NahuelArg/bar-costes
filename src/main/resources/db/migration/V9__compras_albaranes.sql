-- V8: compras. Un albarán (o ticket) con sus líneas.
--
-- Ciclo de vida:  BORRADOR_IA --confirmar--> CONFIRMADO
--                      \--anular--> ANULADO
-- - BORRADOR_IA: lo que leyó la IA. Se puede corregir. NO cuenta para costes ni inventario.
-- - CONFIRMADO: la persona lo revisó. Es inmutable y es la verdad de lo comprado.
-- - ANULADO: borrador descartado (foto equivocada, duplicado...). Se conserva para auditoría.

CREATE TABLE albaran (
  id_albaran       INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  -- NULL en borrador si la IA no reconoce al proveedor; obligatorio al confirmar (CHECK de abajo).
  id_proveedor     INTEGER REFERENCES proveedor (id_proveedor),
  numero_documento VARCHAR(50),
  fecha_albaran    DATE,
  estado           VARCHAR(12) NOT NULL DEFAULT 'BORRADOR_IA'
                   CHECK (estado IN ('BORRADOR_IA', 'CONFIRMADO', 'ANULADO')),
  -- Total con IVA impreso en el documento. Sirve para avisar si las líneas no suman lo mismo.
  total_documento  NUMERIC(12,4) CHECK (total_documento >= 0),
  -- Respuesta cruda de la IA: permite medir después cuánto se equivoca (auditoría).
  extraccion_ia    JSONB,
  creado_en        TIMESTAMPTZ NOT NULL DEFAULT now(),
  confirmado_en    TIMESTAMPTZ,
  -- Optimistic locking (bloqueo optimista): cada UPDATE exige la versión leída y la sube en 1.
  -- Si dos pantallas guardan a la vez, la segunda no encuentra su versión y recibe 409.
  version          INTEGER     NOT NULL DEFAULT 0,

  -- La BD también protege la regla "confirmado = completo", por si algún día alguien
  -- escribe sin pasar por el dominio (un script, otro servicio).
  CONSTRAINT ck_albaran_confirmado_completo CHECK (
    estado <> 'CONFIRMADO'
    OR (confirmado_en IS NOT NULL AND fecha_albaran IS NOT NULL AND id_proveedor IS NOT NULL)
  )
);

-- El mismo documento del mismo proveedor no se carga dos veces (salvo si se anuló).
-- Índice único PARCIAL: solo vigila las filas que cumplen el WHERE.
CREATE UNIQUE INDEX ux_albaran_proveedor_numero
  ON albaran (id_proveedor, numero_documento)
  WHERE numero_documento IS NOT NULL AND estado <> 'ANULADO';

-- Para "compras confirmadas entre dos fechas" (el inventario semanal lo pedirá).
CREATE INDEX ix_albaran_confirmado_fecha ON albaran (fecha_albaran) WHERE estado = 'CONFIRMADO';
CREATE INDEX ix_albaran_proveedor        ON albaran (id_proveedor);

CREATE TABLE albaran_linea (
  id_albaran_linea     INTEGER GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  id_albaran           INTEGER       NOT NULL REFERENCES albaran (id_albaran) ON DELETE CASCADE,
  numero_linea         SMALLINT      NOT NULL CHECK (numero_linea > 0),
  descripcion_original VARCHAR(200)  NOT NULL,          -- texto tal cual del ticket
  -- NULL solo en borrador (la IA no supo a qué formato corresponde). El dominio lo exige al confirmar.
  id_articulo          INTEGER       REFERENCES articulo (id_articulo),
  propuesta_ia         JSONB,                           -- formato o producto nuevo que propone la IA
  cantidad             NUMERIC(12,4) NOT NULL CHECK (cantidad > 0),   -- número de formatos (3 cajas)
  importe              NUMERIC(12,4) NOT NULL CHECK (importe >= 0),   -- total de la línea, CON IVA
  UNIQUE (id_albaran, numero_linea)
);

CREATE INDEX ix_albaran_linea_articulo ON albaran_linea (id_articulo);

-- Trazabilidad: de qué línea de albarán sale cada precio. NULL = alta manual (como hasta ahora).
-- La línea es la verdad; precio es una proyección para que comparador y escandallo no cambien.
ALTER TABLE precio ADD COLUMN id_albaran_linea INTEGER REFERENCES albaran_linea (id_albaran_linea);
CREATE INDEX ix_precio_albaran_linea ON precio (id_albaran_linea);
