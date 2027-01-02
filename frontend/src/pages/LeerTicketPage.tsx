import { useState } from 'react'
import { Bloque, OpcionesAgrupadas } from '../components/Agrupado'
import { Link } from 'react-router'

import {
  useArticulos, useConfirmarLectura, useLeerDocumento, useProductos, useProveedores, useTiposIva,
} from '../api/hooks'
import type {
  CategoriaProducto, ConfirmarLecturaRequest, ConfirmarLecturaResponse, Lectura, LineaLeida, TipoProveedor, UnidadMedida,
} from '../api/types'
import { Ayuda } from '../components/Ayuda'
import { Cabecera, Campo, Chips, MensajeError } from '../components/ui'
import { describirFormato, formatearEuros, hoyISO, parsearDecimal, parsearImporte } from '../lib/formato'
import { prepararArchivo } from '../lib/imagen'
import { CATEGORIAS, OPCIONES_UNIDAD } from '../lib/textos'

/**
 * Leer un ticket o factura con IA, en 3 pasos:
 *   1. Foto o PDF -> se sube y la IA lo lee (no se guarda nada).
 *   2. Revisión: cada línea se puede corregir, cambiar de formato o descartar.
 *   3. Guardar: el backend crea en una transacción lo que haga falta, la compra y los precios.
 *
 * La revisión es obligatoria a propósito (human-in-the-loop): la IA acierta casi
 * siempre, pero una foto borrosa puede confundir un 1 con un 7.
 */
export function LeerTicketPage() {
  const leer = useLeerDocumento()
  const [lectura, setLectura] = useState<Lectura>()
  const [resultado, setResultado] = useState<ConfirmarLecturaResponse>()
  const [preparando, setPreparando] = useState(false)

  async function alElegirArchivo(archivo: File | undefined) {
    if (!archivo) return
    setPreparando(true)
    try {
      const preparado = await prepararArchivo(archivo)
      // Se empieza a leer en cuanto se elige: un toque menos.
      leer.mutate(preparado, { onSuccess: setLectura })
    } finally {
      setPreparando(false)
    }
  }

  function empezarDeNuevo() {
    setLectura(undefined)
    setResultado(undefined)
    leer.reset()
  }

  const ocupado = preparando || leer.isPending

  return (
    <>
      <Cabecera titulo="Leer ticket o factura" />
      <main className="contenido">
        {resultado ? (
          <Resultado resultado={resultado} onOtro={empezarDeNuevo} />
        ) : lectura ? (
          <Revision lectura={lectura} onGuardado={setResultado} onCancelar={empezarDeNuevo} />
        ) : (
          <>
            <Ayuda>
              Haz una foto al ticket, albarán o factura (bien plano y con luz) o elige un PDF.
              La app leerá los productos, cuánto has comprado y sus precios. <strong>Antes de guardar podrás revisarlo
              todo</strong> y corregir lo que haga falta. Los precios se guardan con el IVA incluido.
            </Ayuda>
            {/* <label> envolviendo el input: todo el botón grande es la zona táctil. El input
                queda oculto visualmente pero accesible. accept limita a fotos y PDF; en el
                móvil ofrece cámara o galería. */}
            <label className={`acceso principal-acceso ${ocupado ? 'deshabilitado' : ''}`}>
              <span className="acceso-icono" aria-hidden="true">📷</span>
              <span>
                <strong>{ocupado ? 'Leyendo el documento…' : 'Hacer foto o elegir archivo'}</strong>
                <span className="secundario">
                  {ocupado ? 'Puede tardar hasta un minuto' : 'Foto del ticket, albarán o factura, o un PDF'}
                </span>
              </span>
              <input
                type="file"
                accept="image/*,application/pdf"
                className="solo-lector"
                disabled={ocupado}
                onChange={(e) => alElegirArchivo(e.target.files?.[0])}
              />
            </label>
            {ocupado && <div className="barra-progreso" role="progressbar" aria-label="Leyendo" />}
            <MensajeError error={leer.error} />
          </>
        )}
      </main>
    </>
  )
}

// ---------------------------------------------------------------------------
// Paso 2: revisión
// ---------------------------------------------------------------------------

/** Estado editable de una línea. Los números se guardan como TEXTO (lo que se escribe). */
interface LineaEditable {
  incluir: boolean
  leida: LineaLeida
  idArticulo: number | undefined // formato existente elegido; undefined = formato nuevo
  idProducto: number | undefined // producto existente; undefined = producto nuevo
  nombreProductoNuevo: string
  idTipoIva: number | undefined
  categoria: CategoriaProducto
  envase: string
  unidades: string
  contenido: string
  unidad: UnidadMedida | undefined
  importe: string // de UN formato
  cantidad: string
}

const aTexto = (n: number | null | undefined) => (n === null || n === undefined ? '' : String(n).replace('.', ','))

function desdeLeida(l: LineaLeida): LineaEditable {
  return {
    incluir: true,
    leida: l,
    idArticulo: l.idArticulo ?? undefined,
    idProducto: l.idProducto ?? undefined,
    nombreProductoNuevo: l.nombreProducto ?? l.descripcion,
    idTipoIva: l.idTipoIva ?? undefined,
    categoria: l.categoria ?? 'OTROS',
    envase: l.envase ?? '',
    unidades: String(l.unidadesPorFormato),
    contenido: aTexto(l.contenidoPorUnidad),
    unidad: l.unidadMedida ?? undefined,
    // Dinero siempre con 2 decimales: "13,30" y no "13,3".
    importe: l.importeConIva.toFixed(2).replace('.', ','),
    cantidad: aTexto(l.cantidad),
  }
}

/** Total de la línea: cantidad × precio de un formato. 0 si aún falta algún dato. */
const totalLinea = (l: LineaEditable) => (parsearImporte(l.importe) ?? 0) * (parsearDecimal(l.cantidad, 3) ?? 0)

/** Devuelve qué le falta a una línea, o null si está lista para guardar. */
function queFalta(l: LineaEditable): string | null {
  if (!l.incluir) return null
  if (parsearImporte(l.importe) === null) return 'el importe'
  if ((parsearDecimal(l.cantidad, 3) ?? 0) <= 0) return 'cuántos has comprado'
  if (l.idArticulo !== undefined) return null
  if (l.idProducto === undefined && !l.nombreProductoNuevo.trim()) return 'el producto'
  if (l.idProducto === undefined && l.idTipoIva === undefined) return 'el IVA del producto'
  if (!l.envase.trim()) return 'el envase'
  if (parsearDecimal(l.unidades, 0) === null || Number(l.unidades) < 1) return 'cuántas trae'
  if ((parsearDecimal(l.contenido, 3) ?? 0) <= 0) return 'el contenido'
  if (!l.unidad) return 'la unidad'
  return null
}

function Revision({
  lectura,
  onGuardado,
  onCancelar,
}: {
  lectura: Lectura
  onGuardado: (r: ConfirmarLecturaResponse) => void
  onCancelar: () => void
}) {
  const proveedores = useProveedores()
  const confirmar = useConfirmarLectura()

  const [idProveedor, setIdProveedor] = useState<number | undefined>(lectura.idProveedor ?? undefined)
  const [nombreProveedor, setNombreProveedor] = useState(lectura.proveedorLeido ?? '')
  const [tipoProveedor, setTipoProveedor] = useState<TipoProveedor>()
  const [fecha, setFecha] = useState(lectura.fecha ?? hoyISO())
  const [numeroDocumento, setNumeroDocumento] = useState(lectura.numeroDocumento ?? '')
  const [lineas, setLineas] = useState(lectura.lineas.map(desdeLeida))

  /** Actualiza una línea de forma inmutable (React necesita un array NUEVO para repintar). */
  const cambiar = (i: number, cambios: Partial<LineaEditable>) =>
    setLineas((ls) => ls.map((l, j) => (j === i ? { ...l, ...cambios } : l)))

  const incluidas = lineas.filter((l) => l.incluir)
  const primeraIncompleta = lineas.findIndex((l) => queFalta(l) !== null)
  const faltaProveedor = idProveedor === undefined && (!nombreProveedor.trim() || !tipoProveedor)

  const mensajeBoton = confirmar.isPending
    ? 'Guardando…'
    : faltaProveedor
      ? 'Falta: el proveedor'
      : !fecha
        ? 'Falta: la fecha'
        : incluidas.length === 0
          ? 'No hay líneas marcadas'
          : primeraIncompleta >= 0
            ? `Falta en la línea ${primeraIncompleta + 1}: ${queFalta(lineas[primeraIncompleta])}`
            : `✓ Guardar ${incluidas.length} precio${incluidas.length === 1 ? '' : 's'}`
  const listo = !faltaProveedor && !!fecha && incluidas.length > 0 && primeraIncompleta < 0

  function guardar() {
    const datos: ConfirmarLecturaRequest = {
      proveedor: idProveedor !== undefined
        ? { id: idProveedor, nombreNuevo: null, tipoNuevo: null }
        : { id: null, nombreNuevo: nombreProveedor.trim(), tipoNuevo: tipoProveedor ?? null },
      fecha,
      numeroDocumento: numeroDocumento.trim() || null,
      lineas: incluidas.map((l) => ({
        idArticulo: l.idArticulo ?? null,
        nuevoFormato: l.idArticulo !== undefined ? null : {
          idProducto: l.idProducto ?? null,
          nombreProductoNuevo: l.idProducto === undefined ? l.nombreProductoNuevo.trim() : null,
          idTipoIva: l.idProducto === undefined ? l.idTipoIva ?? null : null,
          categoria: l.idProducto === undefined ? l.categoria : null,
          envase: l.envase.trim(),
          unidadesPorFormato: Number(l.unidades),
          contenidoPorUnidad: parsearDecimal(l.contenido, 3)!,
          unidadMedida: l.unidad!,
        },
        importe: parsearImporte(l.importe)!,
        cantidad: parsearDecimal(l.cantidad, 3)!,
        descripcion: l.leida.descripcion.slice(0, 200),
      })),
    }
    confirmar.mutate(datos, { onSuccess: onGuardado })
  }

  return (
    <>
      <p className="mensaje exito" style={{ margin: 0 }}>
        ✓ He leído {lectura.lineas.length} producto{lectura.lineas.length === 1 ? '' : 's'}.
        Revisa que todo esté bien y pulsa Guardar.
      </p>

      <Bloque numero={1} titulo="¿De quién y de cuándo?">
      <section className="tarjeta contenido" style={{ padding: 16 }}>
        <label className="campo">
          <span>Proveedor</span>
          <select
            value={idProveedor ?? 'nuevo'}
            onChange={(e) => setIdProveedor(e.target.value === 'nuevo' ? undefined : Number(e.target.value))}
          >
            <option value="nuevo">➕ Nuevo: {lectura.proveedorLeido ?? 'escribe el nombre'}</option>
            {proveedores.data?.slice().sort((a, b) => a.nombre.localeCompare(b.nombre, 'es')).map((p) => (
              <option key={p.id} value={p.id}>{p.nombre}</option>
            ))}
          </select>
        </label>
        {idProveedor === undefined && (
          <>
            <Campo etiqueta="Nombre del proveedor nuevo" value={nombreProveedor} maxLength={100}
              onChange={(e) => setNombreProveedor(e.target.value)} />
            <Chips etiqueta="Tipo" valor={tipoProveedor} onCambio={setTipoProveedor}
              opciones={[{ valor: 'MAYORISTA', texto: 'Mayorista' }, { valor: 'SUPERMERCADO', texto: 'Supermercado' }]} />
          </>
        )}
        <Campo etiqueta="Fecha del ticket" type="date" value={fecha} onChange={(e) => setFecha(e.target.value)} />
        <Campo etiqueta="Número del documento (si lo tiene)" value={numeroDocumento} maxLength={50}
          onChange={(e) => setNumeroDocumento(e.target.value)} />
      </section>

      </Bloque>

      <Bloque numero={2} titulo="Productos leídos"
        ayuda="Quita la marca a lo que no quieras guardar. Toca «Cambiar» para corregir una línea.">
      <ul className="lista lista-lectura">
        {lineas.map((l, i) => (
          <li key={i}>
            <LineaRevision numero={i + 1} linea={l} onCambio={(c) => cambiar(i, c)} />
          </li>
        ))}
      </ul>
      </Bloque>

      <p className="total-ticket">
        <span>Total de lo marcado</span>
        <strong>{formatearEuros(incluidas.reduce((suma, l) => suma + totalLinea(l), 0))}</strong>
      </p>
      <p className="secundario" style={{ margin: 0 }}>
        Si no coincide con el total del ticket, revisa las cantidades y los precios.
      </p>

      <MensajeError error={confirmar.error} />
      <div className="barra-accion">
        <button className="boton" type="button" disabled={!listo || confirmar.isPending} onClick={guardar}>
          {mensajeBoton}
        </button>
      </div>
      <button type="button" className="boton secundario-btn" onClick={onCancelar}>
        Descartar y leer otro
      </button>
    </>
  )
}

function LineaRevision({
  numero,
  linea: l,
  onCambio,
}: {
  numero: number
  linea: LineaEditable
  onCambio: (c: Partial<LineaEditable>) => void
}) {
  const articulos = useArticulos()
  const productos = useProductos()
  const tiposIva = useTiposIva()
  const falta = queFalta(l)
  // Las líneas completas y sin dudas se muestran como UNA fila de resumen: revisar un
  // ticket de 15 productos es leer una lista, no rellenar 15 formularios. Las que tienen
  // dudas o les falta algo se abren solas. Si al editar falta algo, se queda abierta.
  const [abierta, setAbierta] = useState(() => queFalta(l) !== null || !!l.leida.dudas)
  const mostrarEditor = abierta || falta !== null

  return (
    <article className={`tarjeta linea-lectura ${l.incluir ? '' : 'descartada'} ${falta ? 'incompleta' : ''}`}>
      <label className="incluir">
        <input type="checkbox" checked={l.incluir} onChange={(e) => onCambio({ incluir: e.target.checked })} />
        <span>
          <strong>{numero}. {l.leida.descripcion}</strong>
          {!l.incluir && <span className="secundario"> · no se guardará</span>}
        </span>
      </label>

      {l.incluir && !mostrarEditor && (
        <button type="button" className="resumen-linea" onClick={() => setAbierta(true)}
          aria-label={`Cambiar ${l.leida.descripcion}`}>
          <span className="secundario">{resumen(l, articulos.data)}</span>
          <span className="resumen-importe">
            <strong>{formatearEuros(totalLinea(l))}</strong>
            <span className="secundario">{l.cantidad} × {l.importe} €</span>
          </span>
          <span className="resumen-cambiar">✎ Cambiar</span>
        </button>
      )}

      {l.incluir && mostrarEditor && (
        <div className="contenido" style={{ padding: 0 }}>
          {l.leida.dudas && <p className="mensaje aviso" style={{ margin: 0 }}>⚠ {l.leida.dudas}</p>}

          <label className="campo">
            <span>Formato de compra</span>
            <select
              value={l.idArticulo ?? 'nuevo'}
              onChange={(e) => onCambio({ idArticulo: e.target.value === 'nuevo' ? undefined : Number(e.target.value) })}
            >
              <option value="nuevo">➕ Es nuevo: crear formato</option>
              <OpcionesAgrupadas
                items={articulos.data?.slice().sort((a, b) => a.nombreProducto.localeCompare(b.nombreProducto, 'es')) ?? []}
                categoriaDe={(a) => a.categoria} valorDe={(a) => a.id}
                textoDe={(a) => `${a.nombreProducto} · ${describirFormato(a)}`} />
            </select>
          </label>

          {l.idArticulo === undefined && (
            <>
              <label className="campo">
                <span>Producto</span>
                <select
                  value={l.idProducto ?? 'nuevo'}
                  onChange={(e) => onCambio({ idProducto: e.target.value === 'nuevo' ? undefined : Number(e.target.value) })}
                >
                  <option value="nuevo">➕ Producto nuevo</option>
                  <OpcionesAgrupadas items={productos.data?.slice().sort((a, b) => a.nombre.localeCompare(b.nombre, 'es')) ?? []}
                    categoriaDe={(p) => p.categoria} valorDe={(p) => p.id} textoDe={(p) => p.nombre} />
                </select>
              </label>
              {l.idProducto === undefined && (
                <>
                  <Campo etiqueta="Nombre del producto" value={l.nombreProductoNuevo} maxLength={100}
                    onChange={(e) => onCambio({ nombreProductoNuevo: e.target.value })} />
                  <label className="campo">
                    <span>Categoría</span>
                    <select value={l.categoria} onChange={(e) => onCambio({ categoria: e.target.value as CategoriaProducto })}>
                      {CATEGORIAS.map((c) => <option key={c.valor} value={c.valor}>{c.icono} {c.texto}</option>)}
                    </select>
                  </label>
                  {tiposIva.data && (
                    <Chips etiqueta="IVA del producto" valor={l.idTipoIva} onCambio={(v) => onCambio({ idTipoIva: v })}
                      opciones={tiposIva.data.map((t) => ({ valor: t.id, texto: `${t.porcentaje} %` }))} />
                  )}
                </>
              )}
              <Campo etiqueta="Envase" placeholder="Botella, Caja, Kilo…" value={l.envase} maxLength={30}
                onChange={(e) => onCambio({ envase: e.target.value })} />
              <div style={{ display: 'grid', gridTemplateColumns: 'minmax(0,1fr) minmax(0,1fr)', gap: 12 }}>
                <Campo etiqueta="¿Cuántas trae?" inputMode="numeric" value={l.unidades}
                  onChange={(e) => onCambio({ unidades: e.target.value })} />
                <Campo etiqueta="Contenido de cada una" inputMode="decimal" value={l.contenido}
                  onChange={(e) => onCambio({ contenido: e.target.value })} />
              </div>
              <Chips etiqueta="Unidad" opciones={OPCIONES_UNIDAD} valor={l.unidad} onCambio={(v) => onCambio({ unidad: v })} />
            </>
          )}

          <Campo etiqueta="¿Cuántos has comprado? (kilos si va al peso)" inputMode="decimal" value={l.cantidad}
            onChange={(e) => onCambio({ cantidad: e.target.value })}
            error={l.cantidad && !((parsearDecimal(l.cantidad, 3) ?? 0) > 0) ? 'Cantidad no válida' : undefined} />
          <Campo etiqueta="Precio de un formato (€, IVA incluido)" inputMode="decimal" value={l.importe}
            onChange={(e) => onCambio({ importe: e.target.value })}
            error={l.importe && parsearImporte(l.importe) === null ? 'Importe no válido' : undefined} />

          {falta && <p className="error-campo" style={{ margin: 0 }}>Falta: {falta}</p>}
          {!falta && (
            <button type="button" className="boton secundario-btn" onClick={() => setAbierta(false)}>
              ✓ Listo
            </button>
          )}
        </div>
      )}
    </article>
  )
}

/**
 * Texto de una línea completa: "Ginebra Bombay Sapphire · Botella 700 ml" (formato nuevo)
 * o el formato existente elegido: "Vermut · Botella 1 L".
 */
function resumen(l: LineaEditable, articulos: { id: number; nombreProducto: string; formato: string;
  unidadesPorFormato: number; contenidoPorUnidad: number; unidadMedida: UnidadMedida }[] | undefined): string {
  if (l.idArticulo !== undefined) {
    const a = articulos?.find((x) => x.id === l.idArticulo)
    return a ? `${a.nombreProducto} · ${describirFormato(a)} (ya existe)` : 'Formato existente'
  }
  const nombre = l.nombreProductoNuevo.trim() || l.leida.nombreProducto || l.leida.descripcion
  return `${nombre} · ${describirFormato({
    formato: l.envase.trim(),
    unidadesPorFormato: Number(l.unidades),
    contenidoPorUnidad: parsearDecimal(l.contenido, 3) ?? 0,
    unidadMedida: l.unidad!,
  })}`
}

// ---------------------------------------------------------------------------
// Paso 3: resultado
// ---------------------------------------------------------------------------

function Resultado({ resultado: r, onOtro }: { resultado: ConfirmarLecturaResponse; onOtro: () => void }) {
  const total = r.preciosNuevos + r.preciosActualizados
  return (
    <div className="contenido" style={{ padding: 0 }}>
      <div className="mensaje exito" role="status">
        <strong>✓ Guardados {total} precio{total === 1 ? '' : 's'}.</strong>
        <ul className="pasos">
          {r.preciosActualizados > 0 && <li>{r.preciosActualizados} ya estaban apuntados ese día y se han actualizado.</li>}
          {r.formatosCreados > 0 && <li>{r.formatosCreados} formato{r.formatosCreados === 1 ? '' : 's'} de compra nuevo{r.formatosCreados === 1 ? '' : 's'}.</li>}
          {r.productosCreados > 0 && <li>{r.productosCreados} producto{r.productosCreados === 1 ? '' : 's'} nuevo{r.productosCreados === 1 ? '' : 's'}.</li>}
          {r.proveedorCreado && <li>Proveedor nuevo creado.</li>}
        </ul>
      </div>
      <button type="button" className="boton" onClick={onOtro}>📷 Leer otro ticket</button>
      <Link className="boton secundario-btn" to="/compras">Ver cuánto he comprado</Link>
      <Link className="boton secundario-btn" to="/comparar">Ver dónde es más barato</Link>
    </div>
  )
}
