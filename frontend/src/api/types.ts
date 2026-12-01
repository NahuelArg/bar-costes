// Tipos TypeScript que reflejan los DTOs del backend (los records *Response y *Request).
// Mantenerlos alineados es responsabilidad nuestra: si cambia un record en Java,
// hay que cambiarlo aquí. (En proyectos grandes se generan con OpenAPI.)

export type UnidadMedida = 'KG' | 'G' | 'ML' | 'L' | 'UNID'
export type TipoProveedor = 'MAYORISTA' | 'SUPERMERCADO'

export interface TipoIva {
  id: number
  porcentaje: number
}

export interface Producto {
  id: number
  nombre: string
  ivaPorcentaje: number
  mermaPorcentaje: number
}

/** Cantidad en que se sirve un producto: "Caña" 500 ML, "Zurito" 350 ML. */
export interface Racion {
  id: number
  nombre: string
  cantidad: number
  unidadMedida: UnidadMedida
}

/** Rendimiento de una ración en un formato concreto (lo calcula el backend). */
export interface RacionCalculada {
  nombre: string
  cantidad: number
  unidadMedida: UnidadMedida
  racionesPorFormato: number
  costePorRacion: number
  costePorRacionConIva: number
}

export interface Proveedor {
  id: number
  nombre: string
  tipoProveedor: TipoProveedor
}

export interface Articulo {
  id: number
  idProducto: number
  nombreProducto: string
  formato: string
  unidadesPorFormato: number
  contenidoPorUnidad: number
  unidadMedida: UnidadMedida
}

export interface Precio {
  id: number
  idArticulo: number
  idProveedor: number
  nombreProveedor: string
  fecha: string // "AAAA-MM-DD": las fechas viajan como texto ISO-8601
  importe: number
}

export interface FilaComparador {
  idArticulo: number
  formato: string
  unidadesPorFormato: number
  contenidoPorUnidad: number
  unidadMedida: UnidadMedida
  idProveedor: number
  nombreProveedor: string
  fechaPrecio: string
  importe: number
  unidadBase: UnidadMedida
  costePorUnidadBase: number
  costePorUnidadBaseConIva: number
  masBarato: boolean
  cantidadFormato: number // contenido total en unidad base (barril: 50)
  cantidadMermada: number // lo que se pierde por la merma (8 % de 50: 4)
  raciones: RacionCalculada[]
}

export interface Comparador {
  idProducto: number
  nombreProducto: string
  ivaPorcentaje: number
  mermaPorcentaje: number
  fechaReferencia: string
  filas: FilaComparador[]
}

// ----- Cuerpos de las peticiones POST -----

export interface ProductoRequest {
  nombre: string
  idTipoIva: number
}

export interface ProveedorRequest {
  nombre: string
  tipo: TipoProveedor
}

export interface ArticuloRequest {
  idProducto: number
  formato: string
  unidadesPorFormato: number
  contenidoPorUnidad: number
  unidadMedida: UnidadMedida
}

export interface PrecioRequest {
  idArticulo: number
  idProveedor: number
  fecha: string
  importe: number
}

export interface RacionRequest {
  nombre: string
  cantidad: number
  unidadMedida: UnidadMedida
}

// ----- Elaboraciones (recetas) y escandallo -----

export interface Elaboracion {
  id: number
  nombre: string
  idTipoIvaVenta: number
  ivaVentaPorcentaje: number
  precioVenta: number | null // en carta, IVA incluido
  foodCostObjetivo: number | null // %
}

export interface ElaboracionRequest {
  nombre: string
  idTipoIvaVenta: number
  precioVenta: number | null
  foodCostObjetivo: number | null
}

export interface IngredienteRequest {
  idProducto: number
  cantidad: number
  unidadMedida: UnidadMedida
}

export interface LineaEscandallo {
  idIngrediente: number
  idProducto: number
  nombreProducto: string
  cantidad: number
  unidadMedida: UnidadMedida
  mermaPorcentaje: number
  tienePrecio: boolean
  // null si el ingrediente no tiene precio vigente:
  nombreProveedor: string | null
  formato: string | null
  unidadesPorFormato: number | null
  contenidoPorUnidad: number | null
  unidadMedidaFormato: UnidadMedida | null
  unidadBase: UnidadMedida
  costePorUnidadBase: number | null
  coste: number | null
}

/** Importes SIN IVA salvo precioVenta y los "ConIva". null = no se puede calcular. */
export interface Escandallo {
  id: number
  nombre: string
  ivaVentaPorcentaje: number
  fechaReferencia: string
  ingredientes: LineaEscandallo[]
  costeTotal: number
  completo: boolean
  foodCostObjetivo: number | null
  precioSugerido: number | null
  precioSugeridoConIva: number | null
  precioVenta: number | null
  precioVentaSinIva: number | null
  margen: number | null
  foodCost: number | null
}
