import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'

import { useArticulos, useCrearPrecio, useProveedores } from '../api/hooks'
import type { Precio } from '../api/types'
import { FormularioArticulo } from '../components/FormularioArticulo'
import { Cabecera, Cargando, Chips, MensajeError, errorDe } from '../components/ui'
import { coincide, describirFormato, formatearEuros, hoyISO, parsearImporte } from '../lib/formato'

/**
 * Pantalla 2: alta rápida de precio, pensada para el pulgar.
 *
 * Flujo en 3 toques:  ① artículo  →  ② proveedor  →  (teclear importe)  →  ③ Guardar
 *  - La fecha viene rellena con hoy (solo se toca si es otra).
 *  - Al elegir proveedor, el foco salta al importe y se abre el teclado numérico.
 *  - Tras guardar, se mantienen proveedor y fecha: al pasar un ticket de compra
 *    entero, cada precio siguiente son 2 toques (artículo + Guardar).
 *  - Desde el comparador se llega con artículo y proveedor ya elegidos
 *    (/precio?articulo=17&proveedor=19): solo falta el importe.
 */
export function AltaPrecioPage() {
  const [params] = useSearchParams()
  const articulos = useArticulos()
  const proveedores = useProveedores()
  const crear = useCrearPrecio()

  // Estado inicial desde la URL (si viene del comparador).
  const [idArticulo, setIdArticulo] = useState<number | undefined>(numeroONada(params.get('articulo')))
  const [idProveedor, setIdProveedor] = useState<number | undefined>(numeroONada(params.get('proveedor')))
  const [fecha, setFecha] = useState(hoyISO())
  const [importe, setImporte] = useState('')
  const [busqueda, setBusqueda] = useState('')
  const [creandoArticulo, setCreandoArticulo] = useState(false)
  const [guardado, setGuardado] = useState<Precio>()

  // useRef: referencia directa al <input> del DOM, para poder darle el foco.
  const refImporte = useRef<HTMLInputElement>(null)

  // useEffect: "efecto secundario" tras pintar. Cuando ya hay artículo y proveedor,
  // ponemos el foco en el importe (en el móvil se abre el teclado numérico solo).
  useEffect(() => {
    if (idArticulo && idProveedor) refImporte.current?.focus()
  }, [idArticulo, idProveedor])

  const articulo = articulos.data?.find((a) => a.id === idArticulo)
  const importeNum = parsearImporte(importe)
  const listo = idArticulo !== undefined && idProveedor !== undefined && importeNum !== null && fecha !== ''

  function guardar(e: FormEvent) {
    e.preventDefault()
    if (!listo) return
    crear.mutate(
      { idArticulo, idProveedor, fecha, importe: importeNum },
      {
        onSuccess: (precio) => {
          setGuardado(precio)
          // Preparado para el siguiente: se limpian artículo e importe.
          setIdArticulo(undefined)
          setImporte('')
          setBusqueda('')
          window.scrollTo({ top: 0, behavior: 'smooth' })
        },
      },
    )
  }

  const articulosFiltrados = (articulos.data ?? [])
    .filter((a) => coincide(`${a.nombreProducto} ${a.formato}`, busqueda))
    .sort((a, b) => a.nombreProducto.localeCompare(b.nombreProducto, 'es'))

  return (
    <>
      <Cabecera titulo="Nuevo precio" />
      <form className="contenido" onSubmit={guardar} noValidate>
        {guardado && (
          // aria-live="polite": el lector de pantalla anuncia el mensaje cuando aparece.
          <div className="mensaje exito" aria-live="polite">
            ✓ Guardado: {formatearEuros(guardado.importe)} en {guardado.nombreProveedor} ({guardado.fecha}).{' '}
            {articuloDeGuardado(guardado, articulos.data) && (
              <Link to={`/comparar/${articuloDeGuardado(guardado, articulos.data)}`}>Ver comparador</Link>
            )}
          </div>
        )}

        {/* ① ARTÍCULO */}
        <section className="campo" aria-labelledby="paso-articulo">
          <span id="paso-articulo">① Artículo</span>

          {articulo ? (
            // Ya elegido: se muestra compacto con opción de cambiarlo.
            <button type="button" className="fila-boton" onClick={() => setIdArticulo(undefined)}>
              <span className="principal">
                <strong>{articulo.nombreProducto}</strong>
                <span className="secundario">{describirFormato(articulo)}</span>
              </span>
              <span className="secundario">Cambiar</span>
            </button>
          ) : creandoArticulo ? (
            <div className="tarjeta">
              <FormularioArticulo
                onCreado={(nuevo) => {
                  setIdArticulo(nuevo.id) // el artículo recién creado queda elegido
                  setCreandoArticulo(false)
                }}
              />
              <button type="button" className="boton secundario-btn" style={{ marginTop: 8 }}
                onClick={() => setCreandoArticulo(false)}>
                Cancelar
              </button>
            </div>
          ) : (
            <>
              <input
                type="search"
                placeholder="🔍 Buscar artículo…"
                aria-label="Buscar artículo"
                value={busqueda}
                onChange={(e) => setBusqueda(e.target.value)}
              />
              {articulos.isPending && <Cargando />}
              <MensajeError error={articulos.error} />
              <ul className="lista">
                {articulosFiltrados.map((a) => (
                  <li key={a.id}>
                    <button type="button" className="fila-boton" onClick={() => setIdArticulo(a.id)}>
                      <span className="principal">
                        <strong>{a.nombreProducto}</strong>
                        <span className="secundario">{describirFormato(a)}</span>
                      </span>
                    </button>
                  </li>
                ))}
              </ul>
              {articulos.isSuccess && articulosFiltrados.length === 0 && (
                <p className="vacio">No hay artículos que coincidan.</p>
              )}
              <button type="button" className="boton secundario-btn" onClick={() => setCreandoArticulo(true)}>
                ＋ Crear artículo nuevo
              </button>
            </>
          )}
        </section>

        {/* ② PROVEEDOR */}
        {proveedores.isPending && <Cargando />}
        {proveedores.data && proveedores.data.length === 0 && (
          <p className="mensaje aviso">
            No hay proveedores. <Link to="/catalogo/proveedores">Crear proveedor</Link>
          </p>
        )}
        {proveedores.data && proveedores.data.length > 0 && (
          <Chips
            etiqueta="② Proveedor"
            opciones={proveedores.data.map((p) => ({ valor: p.id, texto: p.nombre }))}
            valor={idProveedor}
            onCambio={setIdProveedor}
            error={errorDe(crear.error, 'idProveedor')}
          />
        )}

        {/* IMPORTE + FECHA */}
        <label className="campo">
          <span>Importe del formato (€)</span>
          <input
            ref={refImporte}
            className="input-grande"
            inputMode="decimal" // teclado numérico con coma en el móvil
            enterKeyHint="done"
            placeholder="0,00"
            autoComplete="off"
            value={importe}
            onChange={(e) => setImporte(e.target.value)}
            aria-invalid={(importe && importeNum === null) || errorDe(crear.error, 'importe') ? true : undefined}
          />
          {importe && importeNum === null && (
            <span className="error-campo">Escribe un importe válido, p. ej. 18,50</span>
          )}
          {errorDe(crear.error, 'importe') && <span className="error-campo">{errorDe(crear.error, 'importe')}</span>}
        </label>

        <label className="campo">
          <span>Fecha</span>
          {/* type="date": el móvil muestra su calendario nativo. Valor en formato AAAA-MM-DD. */}
          <input type="date" value={fecha} onChange={(e) => setFecha(e.target.value)} />
          {errorDe(crear.error, 'fecha') && <span className="error-campo">{errorDe(crear.error, 'fecha')}</span>}
        </label>

        {/* Errores generales: p. ej. 409 "Ya existe un precio para ... en la fecha ..." */}
        {crear.error && !errorDe(crear.error, 'importe') && <MensajeError error={crear.error} />}

        {/* ③ GUARDAR: pegado abajo, siempre a mano del pulgar. */}
        <div className="barra-accion">
          <button className="boton" type="submit" disabled={!listo || crear.isPending}>
            {crear.isPending ? 'Guardando…' : '③ Guardar precio'}
          </button>
        </div>
      </form>
    </>
  )
}

function numeroONada(texto: string | null): number | undefined {
  const n = Number(texto)
  return texto && Number.isInteger(n) ? n : undefined
}

/** Producto del artículo del precio guardado, para enlazar a su comparador. */
function articuloDeGuardado(precio: Precio, articulos: { id: number; idProducto: number }[] | undefined) {
  return articulos?.find((a) => a.id === precio.idArticulo)?.idProducto
}
