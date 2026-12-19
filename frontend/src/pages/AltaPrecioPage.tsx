import { Ayuda } from '../components/Ayuda'
import { GruposPlegables } from '../components/Agrupado'
import { useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'

import { useArticulos, useCrearPrecio, useProveedores } from '../api/hooks'
import type { Precio } from '../api/types'
import { FormularioArticulo } from '../components/FormularioArticulo'
import { Cabecera, Cargando, Chips, MensajeError, errorDe } from '../components/ui'
import { coincide, describirFormato, formatearEuros, hoyISO, parsearImporte } from '../lib/formato'
import { formatearFecha } from '../lib/textos'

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
  // Si se llega desde un producto (/precio?producto=7), solo se ofrecen SUS artículos.
  const [idProductoFiltro, setIdProductoFiltro] = useState(numeroONada(params.get('producto')))
  const [guardado, setGuardado] = useState<Precio>()

  // useRef: referencia directa al <input> del DOM, para poder darle el foco.
  const refImporte = useRef<HTMLInputElement>(null)

  // useEffect: "efecto secundario" tras pintar. Cuando ya hay artículo y proveedor,
  // ponemos el foco en el importe (en el móvil se abre el teclado numérico solo).
  useEffect(() => {
    if (idArticulo && idProveedor) refImporte.current?.focus()
  }, [idArticulo, idProveedor])

  // Producto sin ningún artículo: no hay nada que elegir, así que abrimos directamente
  // el formulario de crear artículo (con el producto ya puesto). Evita el callejón sin salida.
  const productoSinArticulos =
    idProductoFiltro !== undefined && articulos.isSuccess &&
    !articulos.data.some((a) => a.idProducto === idProductoFiltro)
  useEffect(() => {
    if (productoSinArticulos) setCreandoArticulo(true)
  }, [productoSinArticulos])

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
    .filter((a) => idProductoFiltro === undefined || a.idProducto === idProductoFiltro)
    .filter((a) => coincide(`${a.nombreProducto} ${a.formato}`, busqueda))
    .sort((a, b) => a.nombreProducto.localeCompare(b.nombreProducto, 'es'))

  return (
    <>
      <Cabecera titulo="Nuevo precio" />
      <div className="contenido" style={{ paddingBottom: 0 }}>
        <Link to="/leer" className="boton secundario-btn" style={{ marginBottom: 12 }}>
          📷 ¿Tienes el ticket entero? Léelo con una foto
        </Link>
        <Ayuda>
          Con el ticket en la mano: <strong>① toca lo que compraste</strong>, <strong>② dónde</strong> y
          <strong> ③ escribe lo que pagaste</strong> (el total con IVA). La fecha es hoy; cámbiala solo si
          el ticket es de otro día. Al guardar, el sitio de compra se queda elegido para apuntar el
          siguiente producto del mismo ticket más rápido.
        </Ayuda>
      </div>
      {/*
        OJO: esto es un <div> y NO un <form>. Dentro va FormularioArticulo, que es otro
        <form>, y HTML no permite formularios anidados: al pulsar "Crear artículo" el
        navegador enviaba el formulario de fuera y recargaba la página (se perdía todo).
        El <form> del precio envuelve solo importe, fecha y Guardar (más abajo).
      */}
      <div className="contenido">
        {guardado && (
          // aria-live="polite": el lector de pantalla anuncia el mensaje cuando aparece.
          <div className="mensaje exito" aria-live="polite">
            ✓ Guardado: {formatearEuros(guardado.importe)} en {guardado.nombreProveedor} ({formatearFecha(guardado.fecha)}).{' '}
            {articuloDeGuardado(guardado, articulos.data) && (
              <Link to={`/comparar/${articuloDeGuardado(guardado, articulos.data)}`}>Ver comparador</Link>
            )}{' · '}
            {/* ¿Te has equivocado? Se corrige o se borra en el historial de ese formato y proveedor. */}
            <Link to={`/precios?articulo=${guardado.idArticulo}&proveedor=${guardado.idProveedor}`}>Corregir o borrar</Link>
          </div>
        )}

        {/* ① ARTÍCULO */}
        <section className="campo" aria-labelledby="paso-articulo">
          <span id="paso-articulo">① ¿Qué has comprado?</span>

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
              <p className="secundario" style={{ marginTop: 0 }}>
                El precio se apunta al <strong>formato</strong> en que lo compras
                (p. ej. «Pieza de 7 kg» o «Sobre de 500 g» de jamón). Créalo y queda elegido.
              </p>
              <FormularioArticulo
                idProductoInicial={idProductoFiltro}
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
                placeholder="🔍 Escribe para buscar…"
                aria-label="Buscar producto o formato"
                value={busqueda}
                onChange={(e) => setBusqueda(e.target.value)}
              />
              {articulos.isPending && <Cargando />}
              <MensajeError error={articulos.error} />
              <GruposPlegables
                items={articulosFiltrados}
                categoriaDe={(a) => a.categoria}
                claveDe={(a) => a.id}
                abiertos={busqueda || idProductoFiltro !== undefined ? true : undefined}
                renderItem={(a) => (
                  <button type="button" className="fila-boton" onClick={() => setIdArticulo(a.id)}>
                    <span className="principal">
                      <strong>{a.nombreProducto}</strong>
                      <span className="secundario">{describirFormato(a)}</span>
                    </span>
                  </button>
                )}
              />
              {idProductoFiltro !== undefined && (
                <button type="button" className="boton secundario-btn" onClick={() => setIdProductoFiltro(undefined)}>
                  Ver todos los productos
                </button>
              )}
              {articulos.isSuccess && articulosFiltrados.length === 0 && (
                <p className="vacio">
                  No encuentro nada con ese nombre. Si es la primera vez que lo compras
                  en este formato, créalo con el botón de abajo.
                </p>
              )}
              {idProductoFiltro !== undefined && articulosFiltrados.length > 0 && (
                <p className="secundario" style={{ margin: 0 }}>
                  ¿Lo has comprado en otro formato (p. ej. pack de 4 en vez de 6)? Créalo abajo:
                  la app compara todos los formatos por kilo, litro, unidad o metro.
                </p>
              )}
              <button type="button" className="boton secundario-btn" onClick={() => setCreandoArticulo(true)}>
                {idProductoFiltro !== undefined && articulosFiltrados.length > 0
                  ? '＋ Otro formato de este producto'
                  : '＋ Es nuevo: crear formato de compra'}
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
            etiqueta="② ¿Dónde lo compraste?"
            opciones={proveedores.data.map((p) => ({ valor: p.id, texto: p.nombre }))}
            valor={idProveedor}
            onCambio={setIdProveedor}
            error={errorDe(crear.error, 'idProveedor')}
          />
        )}

        {/* IMPORTE + FECHA + GUARDAR: el único <form> de esta pantalla (aparte del de artículo). */}
        <form className="contenido" style={{ padding: 0 }} onSubmit={guardar} noValidate>
        <label className="campo">
          <span>③ ¿Cuánto pagaste? (€, IVA incluido, lo que pone el ticket)</span>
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
            {/* Si falta algo, el botón lo dice: más claro que un botón gris sin explicación. */}
            {crear.isPending
              ? 'Guardando…'
              : idArticulo === undefined
                ? 'Falta: ① qué compraste'
                : idProveedor === undefined
                  ? 'Falta: ② dónde lo compraste'
                  : importeNum === null
                    ? 'Falta: ③ cuánto pagaste'
                    : '✓ Guardar precio'}
          </button>
        </div>
        </form>
      </div>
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
