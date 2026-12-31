-- Datos INVENTADOS de la demo pública. Lo ejecuta DatosDemo (solo perfil demo) al arrancar
-- y cada noche. No es una migración: Flyway no mira esta carpeta.
-- Las fechas son relativas a hoy para que los precios no envejezcan.

-- CASCADE: también vacía las tablas futuras que dependan de estas (p. ej. inventario).
-- tipo_iva no se toca: lo crea la V2 y la app no permite editarlo.
TRUNCATE proveedor, producto, articulo, precio, racion, elaboracion, ingrediente, albaran, albaran_linea
  RESTART IDENTITY CASCADE;

INSERT INTO proveedor (nombre, tipo) VALUES
  ('Distribuciones Ejemplo', 'MAYORISTA'),
  ('Bebidas Ficticias',      'MAYORISTA'),
  ('Súper Inventado',        'SUPERMERCADO');

INSERT INTO producto (nombre, categoria, id_tipo_iva, merma_porcentaje, unidad_base)
SELECT d.nombre, d.categoria, t.id_tipo_iva, d.merma, d.unidad
FROM (VALUES
  ('Cerveza de barril',   'CERVEZAS',        21, 8,  'L'),
  ('Cerveza en botellín', 'CERVEZAS',        21, 0,  'L'),
  ('Vino tinto crianza',  'VINOS',           21, 3,  'L'),
  ('Vermut rojo',         'LICORES',         21, 2,  'L'),
  ('Refresco de cola',    'REFRESCOS',       21, 0,  'L'),
  ('Café en grano',       'CAFES',           10, 5,  'KG'),
  ('Leche entera',        'LACTEOS',         4,  5,  'L'),
  ('Queso curado',        'LACTEOS',         4,  6,  'KG'),
  ('Jamón serrano',       'CARNES',          10, 5,  'KG'),
  ('Atún en aceite',      'PESCADOS',        10, 0,  'KG'),
  ('Patata',              'FRUTAS_VERDURAS', 4,  15, 'KG'),
  ('Cebolla',             'FRUTAS_VERDURAS', 4,  10, 'KG'),
  ('Barra de pan',        'PANADERIA',       4,  5,  'UNID'),
  ('Huevos',              'DESPENSA',        4,  2,  'UNID'),
  ('Aceite de oliva',     'DESPENSA',        4,  0,  'L'),
  ('Servilletas',         'DESECHABLES',     21, 0,  'UNID')
) AS d (nombre, categoria, iva, merma, unidad)
JOIN tipo_iva t ON t.porcentaje = d.iva;

INSERT INTO articulo (id_producto, formato, unidades_por_formato, contenido_por_unidad, unidad_medida)
SELECT p.id_producto, d.formato, d.unidades, d.contenido, d.medida
FROM (VALUES
  ('Cerveza de barril',   'Barril',   1,   50,    'L'),
  ('Cerveza de barril',   'Barril',   1,   30,    'L'),
  ('Cerveza en botellín', 'Caja',     24,  330,   'ML'),
  ('Vino tinto crianza',  'Caja',     6,   750,   'ML'),
  ('Vermut rojo',         'Botella',  1,   1,     'L'),
  ('Refresco de cola',    'Caja',     24,  350,   'ML'),
  ('Café en grano',       'Paquete',  1,   1,     'KG'),
  ('Leche entera',        'Caja',     6,   1,     'L'),
  ('Queso curado',        'Kilo',     1,   1,     'KG'),
  ('Jamón serrano',       'Kilo',     1,   1,     'KG'),
  ('Atún en aceite',      'Lata',     1,   900,   'G'),
  ('Patata',              'Saco',     1,   10,    'KG'),
  ('Cebolla',             'Malla',    1,   2,     'KG'),
  ('Barra de pan',        'Unidad',   1,   1,     'UNID'),
  ('Huevos',              'Cartón',   30,  1,     'UNID'),
  ('Aceite de oliva',     'Garrafa',  1,   5,     'L'),
  ('Aceite de oliva',     'Botella',  1,   1,     'L'),
  ('Servilletas',         'Paquete',  200, 1,     'UNID')
) AS d (producto, formato, unidades, contenido, medida)
JOIN producto p ON p.nombre = d.producto;

-- Una fila por compra: producto, contenido del formato, proveedor, hace cuántos días, importe CON IVA.
INSERT INTO precio (id_articulo, id_proveedor, fecha, importe)
SELECT a.id_articulo, pr.id_proveedor, CURRENT_DATE - d.dias, d.importe
FROM (VALUES
  ('Cerveza de barril',   50,  'Distribuciones Ejemplo', 95, 104.00),
  ('Cerveza de barril',   50,  'Distribuciones Ejemplo', 40, 108.50),
  ('Cerveza de barril',   50,  'Distribuciones Ejemplo', 6,  112.00),
  ('Cerveza de barril',   30,  'Bebidas Ficticias',      60, 72.00),
  ('Cerveza de barril',   30,  'Bebidas Ficticias',      12, 75.90),
  ('Cerveza en botellín', 330, 'Bebidas Ficticias',      12, 15.60),
  ('Cerveza en botellín', 330, 'Súper Inventado',        20, 17.28),
  ('Vino tinto crianza',  750, 'Bebidas Ficticias',      12, 32.40),
  ('Vino tinto crianza',  750, 'Distribuciones Ejemplo', 70, 30.90),
  ('Vermut rojo',         1,   'Bebidas Ficticias',      26, 7.95),
  ('Refresco de cola',    350, 'Distribuciones Ejemplo', 6,  14.40),
  ('Refresco de cola',    350, 'Súper Inventado',        15, 13.20),
  ('Café en grano',       1,   'Distribuciones Ejemplo', 50, 15.80),
  ('Café en grano',       1,   'Distribuciones Ejemplo', 6,  17.20),
  ('Leche entera',        1,   'Súper Inventado',        3,  5.70),
  ('Leche entera',        1,   'Distribuciones Ejemplo', 6,  6.12),
  ('Queso curado',        1,   'Distribuciones Ejemplo', 20, 13.90),
  ('Jamón serrano',       1,   'Distribuciones Ejemplo', 20, 14.80),
  ('Jamón serrano',       1,   'Súper Inventado',        55, 16.50),
  ('Atún en aceite',      900, 'Distribuciones Ejemplo', 20, 9.60),
  ('Patata',              10,  'Súper Inventado',        3,  8.90),
  ('Patata',              10,  'Distribuciones Ejemplo', 34, 7.80),
  ('Cebolla',             2,   'Súper Inventado',        3,  2.60),
  ('Barra de pan',        1,   'Súper Inventado',        1,  0.85),
  ('Huevos',              1,   'Distribuciones Ejemplo', 34, 5.70),
  ('Huevos',              1,   'Súper Inventado',        10, 6.60),
  ('Aceite de oliva',     5,   'Distribuciones Ejemplo', 34, 27.50),
  ('Aceite de oliva',     1,   'Súper Inventado',        10, 6.10),
  ('Servilletas',         1,   'Distribuciones Ejemplo', 34, 2.10)
) AS d (producto, contenido, proveedor, dias, importe)
JOIN producto p   ON p.nombre = d.producto
JOIN articulo a   ON a.id_producto = p.id_producto AND a.contenido_por_unidad = d.contenido
JOIN proveedor pr ON pr.nombre = d.proveedor;

INSERT INTO racion (id_producto, nombre, cantidad, unidad_medida)
SELECT p.id_producto, d.nombre, d.cantidad, d.medida
FROM (VALUES
  ('Cerveza de barril',  'Caña',         250, 'ML'),
  ('Cerveza de barril',  'Pinta',        500, 'ML'),
  ('Vino tinto crianza', 'Copa',         150, 'ML'),
  ('Vermut rojo',        'Vaso',         100, 'ML'),
  ('Café en grano',      'Café solo',    8,   'G')
) AS d (producto, nombre, cantidad, medida)
JOIN producto p ON p.nombre = d.producto;

-- Recetas de UNA ración: es lo que entiende la pantalla (raciones_por_lote solo está en la API).
INSERT INTO elaboracion (nombre, id_tipo_iva_venta, precio_venta, food_cost_objetivo)
SELECT d.nombre, t.id_tipo_iva, d.precio, d.objetivo
FROM (VALUES
  ('Pincho de tortilla', 2.80, 30),
  ('Pintxo de jamón',    2.50, 30),
  ('Café con leche',     1.70, 25),
  ('Tabla de queso',     9.00, 30),
  ('Bocadillo de atún',  4.50, 35)
) AS d (nombre, precio, objetivo)
CROSS JOIN tipo_iva t WHERE t.porcentaje = 10;

INSERT INTO ingrediente (id_elaboracion, id_producto, cantidad, unidad_medida, merma_porcentaje)
SELECT e.id_elaboracion, p.id_producto, d.cantidad, d.medida, d.merma
FROM (VALUES
  ('Pincho de tortilla', 'Patata',          125,  'G',    20::numeric), -- pelar y freír pierde más que lo general
  ('Pincho de tortilla', 'Huevos',          1,    'UNID', NULL),
  ('Pincho de tortilla', 'Cebolla',         25,   'G',    NULL),
  ('Pincho de tortilla', 'Aceite de oliva', 20,   'ML',   NULL),
  ('Pintxo de jamón',    'Jamón serrano',   30,   'G',    NULL),
  ('Pintxo de jamón',    'Barra de pan',    0.125,'UNID', NULL),
  ('Café con leche',     'Café en grano',   8,    'G',    NULL),
  ('Café con leche',     'Leche entera',    130,  'ML',   NULL),
  ('Tabla de queso',     'Queso curado',    180,  'G',    NULL),
  ('Tabla de queso',     'Barra de pan',    0.5,  'UNID', NULL),
  ('Bocadillo de atún',  'Atún en aceite',  80,   'G',    NULL),
  ('Bocadillo de atún',  'Barra de pan',    0.5,  'UNID', NULL)
) AS d (receta, producto, cantidad, medida, merma)
JOIN elaboracion e ON e.nombre = d.receta
JOIN producto p    ON p.nombre = d.producto
ORDER BY e.id_elaboracion;

-- Compras (de momento solo se ven por la API, GET /api/albaranes): uno confirmado y un borrador.
INSERT INTO albaran (id_proveedor, numero_documento, fecha_albaran, estado, total_documento, confirmado_en)
SELECT id_proveedor, 'DEMO-0001', CURRENT_DATE - 6, 'CONFIRMADO', 143.60, now() - INTERVAL '6 days'
FROM proveedor WHERE nombre = 'Distribuciones Ejemplo'
UNION ALL
SELECT id_proveedor, 'DEMO-0002', CURRENT_DATE - 1, 'BORRADOR_IA', 48.00, NULL
FROM proveedor WHERE nombre = 'Bebidas Ficticias';

INSERT INTO albaran_linea (id_albaran, numero_linea, descripcion_original, id_articulo, cantidad, importe)
SELECT al.id_albaran, d.linea, d.descripcion, a.id_articulo, 1, d.importe
FROM (VALUES
  ('DEMO-0001', 1, 'BARRIL CERVEZA 50L',   'Cerveza de barril',   50,  112.00),
  ('DEMO-0001', 2, 'COLA LATA 35CL C/24',  'Refresco de cola',    350, 14.40),
  ('DEMO-0001', 3, 'CAFE GRANO 1KG',       'Café en grano',       1,   17.20),
  ('DEMO-0002', 1, 'BOTELLIN 33CL C/24',   'Cerveza en botellín', 330, 15.60),
  ('DEMO-0002', 2, 'CRIANZA 75CL C/6',     'Vino tinto crianza',  750, 32.40)
) AS d (documento, linea, descripcion, producto, contenido, importe)
JOIN albaran al ON al.numero_documento = d.documento
JOIN producto p ON p.nombre = d.producto
JOIN articulo a ON a.id_producto = p.id_producto AND a.contenido_por_unidad = d.contenido;

-- Los precios del albarán confirmado apuntan a su línea, como hace la app al confirmar.
UPDATE precio pr SET id_albaran_linea = l.id_albaran_linea
FROM albaran_linea l JOIN albaran al ON al.id_albaran = l.id_albaran
WHERE al.estado = 'CONFIRMADO' AND pr.id_articulo = l.id_articulo
  AND pr.id_proveedor = al.id_proveedor AND pr.fecha = al.fecha_albaran;
