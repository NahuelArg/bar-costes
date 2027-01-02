// Tipos TypeScript que reflejan los DTOs del backend (los records *Response y *Request).
// Mantenerlos alineados es responsabilidad nuestra: si cambia un record en Java,
// hay que cambiarlo aquí. (En proyectos grandes se generan con OpenAPI.)

export type UnidadMedida = 'KG' | 'G' | 'ML' | 'L' | 'UNID' | 'M'
export type TipoProveedor = 'MAYORISTA' | 'SUPERMERCADO'
export type CategoriaProducto =
  | 'CERVEZAS' | 'VINOS' | 'LICORES' | 'REFRESCOS' | 'CAFES' | 'LACTEOS' | 'CARNES'
  | 'PESCADOS' | 'FRUTAS_VERDURAS' | 'PANADERIA' | 'DESPENSA' | 'PREPARADOS' | 'DESECHABLES' | 'OTROS'

export interface TipoIva {
  id: number
  porcentaje: number
}

export interface Producto {
  id: number
  nombre: string
  ivaPorcentaje: number
  mermaPorcentaje: number
  categoria: CategoriaProducto
  /** KG, L, UNID o M. null hasta que el producto tiene su primer formato, ración o receta. */
  unidadBase: 'KG' | 'L' | 'UNID' | 'M' | null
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
  categoria: CategoriaProducto // la del producto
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
  categoria: CategoriaProducto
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
  racionesPorLote: number // raciones que salen de la receta (1 tortilla -> 8 pinchos)
}

export interface ElaboracionRequest {
  nombre: string
  idTipoIvaVenta: number
  precioVenta: number | null
  foodCostObjetivo: number | null
  racionesPorLote?: number | null // opcional: si no se envía, 1
}

export interface IngredienteRequest {
  idProducto: number
  cantidad: number
  unidadMedida: UnidadMedida
  mermaPorcentaje?: number | null // opcional: merma en esta receta; si no, la del producto
}

export interface LineaEscandallo {
  idIngrediente: number
  idProducto: number
  nombreProducto: string
  cantidad: number
  unidadMedida: UnidadMedida
  mermaPorcentaje: number // la aplicada
  mermaPropia: boolean // true si es la de la receta y no la del producto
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

/** TODO con IVA (coste, precio de carta, margen). null = no se puede calcular. */
export interface Escandallo {
  id: number
  nombre: string
  ivaVentaPorcentaje: number
  fechaReferencia: string
  ingredientes: LineaEscandallo[]
  costeTotal: number // por ración
  racionesPorLote: number
  costeLote: number // receta entera
  completo: boolean
  foodCostObjetivo: number | null
  precioSugerido: number | null
  precioVenta: number | null
  margen: number | null
  foodCost: number | null
}

// ----- Lectura de tickets y facturas con IA -----

export interface LineaLeida {
  descripcion: string
  idArticulo: number | null
  idProducto: number | null
  nombreProducto: string | null
  categoria: CategoriaProducto
  envase: string | null
  unidadesPorFormato: number
  contenidoPorUnidad: number | null
  unidadMedida: UnidadMedida | null
  precioSinIva: number
  ivaPorcentaje: number
  idTipoIva: number | null
  importeConIva: number // de UN formato
  dudas: string | null
  cantidad: number | null // formatos comprados (kilos si va al peso); null si no se pudo leer
}

export interface Lectura {
  proveedorLeido: string | null
  idProveedor: number | null
  fecha: string | null
  numeroDocumento: string | null
  lineas: LineaLeida[]
}

export interface ConfirmarLecturaRequest {
  proveedor: { id: number | null; nombreNuevo: string | null; tipoNuevo: TipoProveedor | null }
  fecha: string
  numeroDocumento: string | null
  lineas: {
    idArticulo: number | null
    nuevoFormato: {
      idProducto: number | null
      nombreProductoNuevo: string | null
      idTipoIva: number | null
      categoria: CategoriaProducto | null
      envase: string
      unidadesPorFormato: number
      contenidoPorUnidad: number
      unidadMedida: UnidadMedida
    } | null
    importe: number // de UN formato
    cantidad: number
    descripcion: string
  }[]
}

export interface ConfirmarLecturaResponse {
  preciosNuevos: number
  preciosActualizados: number
  formatosCreados: number
  productosCreados: number
  proveedorCreado: boolean
}

// ----- Estadísticas de compras -----

export type PeriodoCompras = 'DIA' | 'SEMANA' | 'MES' | 'ANIO'

/** Un formato comprado a un proveedor en el periodo. Los precios son de UN formato, con IVA. */
export interface CompraPorProveedor {
  idProveedor: number
  proveedor: string
  formato: { idArticulo: number; envase: string; unidades: number; contenido: number; unidadMedida: UnidadMedida }
  cantidad: number
  gastado: number
  precioMedio: number
  precioMinimo: number
  precioMaximo: number
  ultimaCompra: string
}

export interface CompraPorProducto {
  idProducto: number
  nombre: string
  categoria: CategoriaProducto
  unidadBase: UnidadMedida
  cantidad: number // en unidad base
  gastado: number
  precioMedio: number // por unidad base
  compras: CompraPorProveedor[]
}

export interface EstadisticasCompras {
  periodo: PeriodoCompras
  desde: string
  hasta: string
  gastado: number
  numeroCompras: number
  productos: CompraPorProducto[]
}
