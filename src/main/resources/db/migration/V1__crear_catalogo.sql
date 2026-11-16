-- V1: catalogo de productos, articulos, proveedores y precios

CREATE TABLE tipo_iva (
  id_tipo_iva SERIAL PRIMARY KEY,
  porcentaje  NUMERIC(4,2) NOT NULL
);

CREATE TABLE proveedor (
  id_proveedor SERIAL PRIMARY KEY,
  nombre       VARCHAR(100) NOT NULL,
  tipo         VARCHAR(20)  NOT NULL
               CHECK (tipo IN ('MAYORISTA', 'SUPERMERCADO'))
);

CREATE TABLE producto (
  id_producto SERIAL PRIMARY KEY,
  nombre      VARCHAR(100) NOT NULL,
  id_tipo_iva INTEGER NOT NULL REFERENCES tipo_iva(id_tipo_iva)
);

CREATE TABLE articulo (
  id_articulo          SERIAL PRIMARY KEY,
  id_producto          INTEGER NOT NULL REFERENCES producto(id_producto),
  formato              VARCHAR(30) NOT NULL,
  unidades_por_formato INTEGER NOT NULL CHECK (unidades_por_formato > 0),
  contenido_por_unidad NUMERIC(10,3) NOT NULL CHECK (contenido_por_unidad > 0),
  unidad_medida        VARCHAR(10) NOT NULL
                       CHECK (unidad_medida IN ('KG', 'G', 'ML', 'L', 'UNID'))
);

CREATE TABLE precio (
  id_precio    SERIAL PRIMARY KEY,
  id_articulo  INTEGER NOT NULL REFERENCES articulo(id_articulo),
  id_proveedor INTEGER NOT NULL REFERENCES proveedor(id_proveedor),
  fecha        DATE NOT NULL,
  importe      NUMERIC(10,2) NOT NULL CHECK (importe >= 0),
  UNIQUE (id_articulo, id_proveedor, fecha)
);