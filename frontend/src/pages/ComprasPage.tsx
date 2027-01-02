import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'

import { useEstadisticasCompras } from '../api/hooks'
import type { CompraPorProducto, CompraPorProveedor, PeriodoCompras } from '../api/types'
import { Ayuda } from '../components/Ayuda'
import { Cabecera, Campo, Cargando, Chips, MensajeError } from '../components/ui'
import { coincide, describirFormato, formatearEuros, formatearNumero, hoyISO } from '../lib/formato'
import { moverPeriodo, PERIODOS, tituloPeriodo } from '../lib/periodos'
import { cantidadConUnidad, categoria, formatearFecha, porUnidad } from '../lib/textos'

/**
 * Cuánto se ha comprado: /compras?periodo=MES&fecha=2027-01-02
 * Periodo y fecha van en la URL: se puede recargar o volver atrás sin perder dónde estabas.
 */
export function ComprasPage() {
  const [params, setParams] = useSearchParams()
  const hoy = hoyISO()
  const periodo = PERIODOS.find((p) => p.valor === params.get('periodo'))?.valor ?? 'MES'
  const fechaUrl = params.get('fecha')
  const fecha = fechaUrl && esFecha(fechaUrl) ? fechaUrl : hoy
  const [busqueda, setBusqueda] = useState('')
  const compras = useEstadisticasCompras(periodo, fecha)

  // replace: cambiar de periodo no llena el botón "atrás" de pasos intermedios.
  const ir = (p: PeriodoCompras, f: string) => setParams({ periodo: p, fecha: f }, { replace: true })

  const datos = compras.data
  const productos = datos?.productos.filter((p) => coincide(p.nombre, busqueda)) ?? []

  return (
    <>
      <Cabecera titulo="Lo que he comprado" />
      <main className="contenido">
        <Chips etiqueta="Ver por" opciones={PERIODOS} valor={periodo} onCambio={(p) => ir(p, fecha)} />

        <div className="selector-periodo">
          <button type="button" className="boton-cabecera" aria-label="Periodo anterior"
            onClick={() => ir(periodo, moverPeriodo(periodo, fecha, -1))}>‹</button>
          <strong aria-live="polite">{tituloPeriodo(periodo, fecha)}</strong>
          <button type="button" className="boton-cabecera" aria-label="Periodo siguiente"
            // Se compara con el final del periodo que devuelve el servidor: no hay compras futuras.
            disabled={!datos || datos.hasta >= hoy}
            onClick={() => ir(periodo, moverPeriodo(periodo, fecha, 1))}>›</button>
        </div>
        <Campo etiqueta="Ir a una fecha" type="date" value={fecha} max={hoy}
          onChange={(e) => e.target.value && ir(periodo, e.target.value)} />

        {compras.isPending && <Cargando />}
        <MensajeError error={compras.error} />

        {datos && (
          <section className="tarjeta resumen-coste">
            <span className="secundario">Gastado en total</span>
            <strong className="cifra-grande">{formatearEuros(datos.gastado)}</strong>
            <span className="secundario">
              {plural(datos.numeroCompras, 'compra', 'compras')} · {plural(datos.productos.length, 'producto', 'productos')}
            </span>
          </section>
        )}

        {datos?.productos.length === 0 && (
          <p className="vacio">
            No hay compras guardadas en estas fechas. <Link to="/leer">Lee un ticket</Link> para apuntar una.
          </p>
        )}

        {datos && datos.productos.length > 0 && (
          <>
            <Campo etiqueta="Buscar producto" type="search" value={busqueda}
              onChange={(e) => setBusqueda(e.target.value)} />
            {productos.length === 0 && <p className="vacio">Ningún producto coincide.</p>}
            <ul className="lista">
              {productos.map((p) => (
                <li key={`${p.idProducto}-${p.unidadBase}`}><TarjetaProducto producto={p} /></li>
              ))}
            </ul>
          </>
        )}

        <Ayuda>
          Aquí cuentan los tickets y facturas leídos con foto, por la fecha del documento. Los
          precios apuntados a mano no cuentan, porque no dicen cuánto se compró. Todo lleva el IVA
          incluido.
        </Ayuda>
      </main>
    </>
  )
}

function TarjetaProducto({ producto: p }: { producto: CompraPorProducto }) {
  return (
    <article className="tarjeta oferta">
      <div className="principal">
        <span className="proveedor"><span aria-hidden="true">{categoria(p.categoria).icono}</span> {p.nombre}</span>
        <span>{cantidadConUnidad(p.cantidad, p.unidadBase)}</span>
        <span className="secundario">a {formatearEuros(p.precioMedio)} {porUnidad(p.unidadBase)} de media</span>
      </div>
      <div className="coste"><strong>{formatearEuros(p.gastado)}</strong></div>
      <ul className="rendimiento compras-proveedor">
        {p.compras.map((c) => (
          <li key={`${c.idProveedor}-${c.formato.idArticulo}`}><FilaProveedor compra={c} /></li>
        ))}
      </ul>
    </article>
  )
}

function FilaProveedor({ compra: c }: { compra: CompraPorProveedor }) {
  const formato = describirFormato({
    formato: c.formato.envase,
    unidadesPorFormato: c.formato.unidades,
    contenidoPorUnidad: c.formato.contenido,
    unidadMedida: c.formato.unidadMedida,
  })
  const medio = formatearEuros(c.precioMedio)
  // Se comparan ya formateados: una diferencia de milésimas no es un cambio de precio.
  const [minimo, maximo] = [formatearEuros(c.precioMinimo), formatearEuros(c.precioMaximo)]
  return (
    <>
      <div className="fila-rendimiento">
        <strong>{c.proveedor}</strong>
        <strong className="cifras">{formatearEuros(c.gastado)}</strong>
      </div>
      <div className="secundario">{formatearNumero(c.cantidad)} × {formato}, a {medio}{minimo !== maximo && ' de media'}</div>
      {minimo !== maximo && <div className="secundario">El precio ha ido de {minimo} a {maximo}</div>}
      <div className="secundario">Última compra: {formatearFecha(c.ultimaCompra)}</div>
    </>
  )
}

const plural = (n: number, uno: string, varios: string) => `${n} ${n === 1 ? uno : varios}`

/** La URL la puede escribir cualquiera: "2027-02-31" o "hola" no valen. */
function esFecha(texto: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(texto)) return false
  const d = new Date(`${texto}T00:00:00Z`)
  return !Number.isNaN(d.getTime()) && d.toISOString().startsWith(texto)
}
