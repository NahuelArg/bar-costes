import { useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router'

import {
  useActualizarElaboracion, useAnadirIngrediente, useBorrarElaboracion, useBorrarIngrediente, useElaboraciones,
  useEscandallo, useProductos, useTiposIva,
} from '../api/hooks'
import type { Elaboracion, Escandallo, LineaEscandallo, UnidadMedida } from '../api/types'
import { BotonBorrar } from '../components/Editable'
import { Cabecera, Campo, Cargando, Chips, MensajeError, errorDe } from '../components/ui'
import { describirFormato, formatearEuros, formatearNumero, parsearDecimal } from '../lib/formato'

/**
 * Escandallo de una receta: ingredientes con su coste (precio vigente más barato y
 * merma), coste total, precio de venta sugerido y margen con el precio de carta.
 */
export function RecetaPage() {
  const id = Number(useParams().id)
  const navigate = useNavigate()
  const escandallo = useEscandallo(id)
  // Los datos editables (precio, objetivo, IVA) vienen del listado de elaboraciones.
  const elaboracion = useElaboraciones().data?.find((e) => e.id === id)
  const borrar = useBorrarElaboracion()
  const datos = escandallo.data

  return (
    <>
      <Cabecera
        titulo={datos?.nombre ?? 'Receta'}
        accion={<button className="boton-cabecera" onClick={() => navigate('/recetas')}>Recetas</button>}
      />
      <main className="contenido">
        {escandallo.isPending && <Cargando />}
        <MensajeError error={escandallo.error} />
        {datos && (
          <>
            <ResumenCoste datos={datos} />
            <Ingredientes id={id} lineas={datos.ingredientes} />
            {elaboracion && <PrecioVenta key={elaboracion.id} elaboracion={elaboracion} datos={datos} />}
            {/* Al borrar, volvemos al listado: esta receta ya no existe. */}
            <BotonBorrar id={id} nombre={datos.nombre} mutacion={borrar} onBorrado={() => navigate('/recetas')} />
          </>
        )}
      </main>
    </>
  )
}

function ResumenCoste({ datos }: { datos: Escandallo }) {
  return (
    <section className="tarjeta resumen-coste" aria-label="Coste de la receta">
      <span className="secundario">Coste de ingredientes (sin IVA)</span>
      <strong className="cifra-grande">{formatearEuros(datos.costeTotal)}</strong>
      {!datos.completo && (
        // Aviso importante: si falta un precio, el coste se queda corto y el margen sale inflado.
        <p className="mensaje aviso" role="status">
          ⚠ Falta el precio de algún ingrediente: el coste real es mayor que el mostrado.
        </p>
      )}
    </section>
  )
}

function Ingredientes({ id, lineas }: { id: number; lineas: LineaEscandallo[] }) {
  const borrar = useBorrarIngrediente(id)
  return (
    <section aria-labelledby="titulo-ingredientes">
      <h2 id="titulo-ingredientes" className="titulo-grupo">Ingredientes</h2>
      {lineas.length === 0 && <p className="vacio">Añade el primer ingrediente abajo.</p>}
      <ul className="lista">
        {lineas.map((l) => (
          <li key={l.idIngrediente} className="tarjeta linea-ingrediente">
            <div className="principal">
              <strong>{l.nombreProducto}</strong>
              <span>{formatearNumero(l.cantidad)} {l.unidadMedida}</span>
              {l.tienePrecio ? (
                <span className="secundario">
                  {describirFormato({
                    formato: l.formato!, unidadesPorFormato: l.unidadesPorFormato!,
                    contenidoPorUnidad: l.contenidoPorUnidad!, unidadMedida: l.unidadMedidaFormato!,
                  })} · {l.nombreProveedor} · {formatearEuros(l.costePorUnidadBase!)}/{l.unidadBase}
                  {l.mermaPorcentaje > 0 && ` · merma ${formatearNumero(l.mermaPorcentaje)} %`}
                </span>
              ) : (
                <span className="etiqueta aviso">
                  ⚠ Sin precio en {l.unidadBase}. <Link to="/precio">Añadir precio</Link>
                </span>
              )}
            </div>
            <div className="lado-derecho">
              <strong className="coste-linea">{l.coste !== null ? formatearEuros(l.coste) : '—'}</strong>
              <button type="button" className="boton-icono" aria-label={`Quitar ${l.nombreProducto}`}
                onClick={() => window.confirm(`¿Quitar ${l.nombreProducto} de la receta?`) && borrar.mutate(l.idIngrediente)}>
                ✕
              </button>
            </div>
          </li>
        ))}
      </ul>
      <MensajeError error={borrar.error} />
      <FormularioIngrediente id={id} />
    </section>
  )
}

const UNIDADES: { valor: UnidadMedida; texto: string }[] = [
  { valor: 'G', texto: 'G' }, { valor: 'KG', texto: 'KG' }, { valor: 'ML', texto: 'ML' },
  { valor: 'L', texto: 'L' }, { valor: 'UNID', texto: 'UNID' },
]

function FormularioIngrediente({ id }: { id: number }) {
  const productos = useProductos()
  const anadir = useAnadirIngrediente(id)
  const [idProducto, setIdProducto] = useState('')
  const [cantidad, setCantidad] = useState('')
  const [unidad, setUnidad] = useState<UnidadMedida>('G')
  const cantidadNum = parsearDecimal(cantidad, 3)

  function enviar(e: FormEvent) {
    e.preventDefault()
    anadir.mutate(
      {
        idProducto: idProducto ? Number(idProducto) : (null as unknown as number),
        cantidad: cantidadNum as number,
        unidadMedida: unidad,
      },
      { onSuccess: () => { setIdProducto(''); setCantidad('') } },
    )
  }

  return (
    <form onSubmit={enviar} className="tarjeta contenido" style={{ marginTop: 8 }} noValidate>
      <label className="campo">
        <span>Añadir ingrediente</span>
        <select value={idProducto} onChange={(e) => setIdProducto(e.target.value)}
          aria-invalid={errorDe(anadir.error, 'idProducto') ? true : undefined}>
          <option value="">Elige un producto…</option>
          {productos.data?.slice().sort((a, b) => a.nombre.localeCompare(b.nombre, 'es')).map((p) => (
            <option key={p.id} value={p.id}>{p.nombre}</option>
          ))}
        </select>
        {errorDe(anadir.error, 'idProducto') && <span className="error-campo">{errorDe(anadir.error, 'idProducto')}</span>}
      </label>
      <Campo etiqueta="Cantidad" inputMode="decimal" placeholder="25" value={cantidad}
        onChange={(e) => setCantidad(e.target.value)}
        error={cantidad && cantidadNum === null ? 'Cantidad no válida' : errorDe(anadir.error, 'cantidad')} />
      <Chips etiqueta="Unidad" opciones={UNIDADES} valor={unidad} onCambio={setUnidad} />
      {anadir.error && !errorDe(anadir.error, 'idProducto') && !errorDe(anadir.error, 'cantidad') && (
        <MensajeError error={anadir.error} />
      )}
      <button className="boton" type="submit" disabled={anadir.isPending}>＋ Añadir</button>
    </form>
  )
}

function PrecioVenta({ elaboracion, datos }: { elaboracion: Elaboracion; datos: Escandallo }) {
  const tiposIva = useTiposIva()
  const actualizar = useActualizarElaboracion(elaboracion.id)
  // Los inputs guardan TEXTO (lo que escribe el usuario, con coma); se convierte al guardar.
  const aTexto = (n: number | null) => (n === null ? '' : formatearNumero(n))
  const [precio, setPrecio] = useState(aTexto(elaboracion.precioVenta))
  const [objetivo, setObjetivo] = useState(aTexto(elaboracion.foodCostObjetivo))
  const [idIva, setIdIva] = useState(elaboracion.idTipoIvaVenta)
  const [nombre, setNombre] = useState(elaboracion.nombre)

  // Campo vacío = null (opcional). Texto inválido = undefined (bloquea el guardado).
  const leer = (t: string) => (t.trim() === '' ? null : parsearDecimal(t, 2) ?? undefined)
  const precioNum = leer(precio)
  const objetivoNum = leer(objetivo)

  function guardar(e: FormEvent) {
    e.preventDefault()
    if (precioNum === undefined || objetivoNum === undefined) return
    actualizar.mutate({ nombre, idTipoIvaVenta: idIva, precioVenta: precioNum, foodCostObjetivo: objetivoNum })
  }

  // Color del food cost: verde si cumple el objetivo (o <= 35 % si no hay objetivo).
  const limite = datos.foodCostObjetivo ?? 35
  const foodCostBien = datos.foodCost !== null && datos.foodCost <= limite

  return (
    <section className="tarjeta contenido" style={{ padding: 16 }} aria-labelledby="titulo-venta">
      <h2 id="titulo-venta" className="titulo-grupo" style={{ margin: 0 }}>Precio de venta</h2>

      {/* Resultados primero: es lo que se viene a consultar */}
      {datos.precioSugeridoConIva !== null && (
        <p className="mensaje exito" style={{ margin: 0 }}>
          Para un food cost del {formatearNumero(datos.foodCostObjetivo!)} %, ponlo en carta a{' '}
          <strong>{formatearEuros(datos.precioSugeridoConIva)}</strong>{' '}
          <span className="secundario">({formatearEuros(datos.precioSugerido!)} sin IVA)</span>
        </p>
      )}
      {datos.margen !== null && (
        <div className={`mensaje ${foodCostBien ? 'exito' : 'aviso'}`}>
          Con {formatearEuros(datos.precioVenta!)} en carta ganas{' '}
          <strong>{formatearEuros(datos.margen)}</strong> por unidad
          {datos.foodCost !== null && <> · food cost <strong>{formatearNumero(datos.foodCost)} %</strong></>}
          <div className="secundario">Precio sin IVA: {formatearEuros(datos.precioVentaSinIva!)}</div>
        </div>
      )}

      <form onSubmit={guardar} className="contenido" style={{ padding: 0 }} noValidate>
        <Campo etiqueta="Nombre de la receta" value={nombre} maxLength={100}
          onChange={(e) => setNombre(e.target.value)} error={errorDe(actualizar.error, 'nombre')} />
        <div style={{ display: 'grid', gridTemplateColumns: 'minmax(0,1fr) minmax(0,1fr)', gap: 12 }}>
          <Campo etiqueta="Precio carta (€)" inputMode="decimal" placeholder="2,50" value={precio}
            onChange={(e) => setPrecio(e.target.value)}
            error={precioNum === undefined ? 'No válido' : errorDe(actualizar.error, 'precioVenta')} />
          <Campo etiqueta="Food cost obj. (%)" inputMode="decimal" placeholder="30" value={objetivo}
            onChange={(e) => setObjetivo(e.target.value)}
            error={objetivoNum === undefined ? 'No válido' : errorDe(actualizar.error, 'foodCostObjetivo')} />
        </div>
        {tiposIva.data && (
          <Chips etiqueta="IVA de venta" valor={idIva} onCambio={setIdIva}
            opciones={tiposIva.data.map((t) => ({ valor: t.id, texto: `${t.porcentaje} %` }))} />
        )}
        <MensajeError error={actualizar.error} />
        <button className="boton" type="submit"
          disabled={precioNum === undefined || objetivoNum === undefined || actualizar.isPending}>
          {actualizar.isPending ? 'Guardando…' : 'Guardar'}
        </button>
      </form>
    </section>
  )
}
