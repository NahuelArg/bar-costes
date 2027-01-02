import { useState, type FormEvent } from 'react'
import { Bloque, OpcionesAgrupadas } from '../components/Agrupado'
import { Link, useNavigate, useParams } from 'react-router'

import {
  useActualizarElaboracion, useAnadirIngrediente, useBorrarElaboracion, useBorrarIngrediente, useElaboraciones,
  useEscandallo, useProductos, useUnidadesPorKilo,
} from '../api/hooks'
import type { Elaboracion, Escandallo, LineaEscandallo, UnidadMedida } from '../api/types'
import { BotonBorrar } from '../components/Editable'
import { Cabecera, Campo, Cargando, Chips, MensajeError, errorDe } from '../components/ui'
import { describirFormato, formatearEuros, formatearNumero, parsearDecimal } from '../lib/formato'
import { cantidadConUnidad, OPCIONES_UNIDAD, porUnidad } from '../lib/textos'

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
            {/* Arriba, el dato que se viene a buscar; debajo, los pasos numerados. */}
            <ResumenCoste datos={datos} />
            <Bloque numero={1} titulo="¿Qué lleva?" ayuda="Los ingredientes de UNA unidad, con su cantidad.">
              <Ingredientes id={id} lineas={datos.ingredientes} />
            </Bloque>
            <Bloque numero={2} titulo="¿A cuánto venderlo?" ayuda="Pon tu precio de carta y el % de coste que buscas.">
              {elaboracion && <PrecioVenta key={elaboracion.id} elaboracion={elaboracion} datos={datos} />}
            </Bloque>
            <Bloque titulo="Otras opciones">
            {/* Al borrar, volvemos al listado: esta receta ya no existe. */}
              <BotonBorrar id={id} nombre={datos.nombre} mutacion={borrar} onBorrado={() => navigate('/recetas')} />
            </Bloque>
          </>
        )}
      </main>
    </>
  )
}

function ResumenCoste({ datos }: { datos: Escandallo }) {
  return (
    <section className="tarjeta resumen-coste" aria-label="Coste de la receta">
      <span className="secundario">Lo que te cuestan los ingredientes de una unidad (IVA incluido)</span>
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
    <section aria-label="Ingredientes">
      {lineas.length === 0 && <p className="vacio">Añade el primer ingrediente abajo.</p>}
      <ul className="lista">
        {lineas.map((l) => (
          <li key={l.idIngrediente} className="tarjeta linea-ingrediente">
            <div className="principal">
              <strong>{l.nombreProducto}</strong>
              <span>{cantidadConUnidad(l.cantidad, l.unidadMedida)}</span>
              {l.tienePrecio ? (
                <span className="secundario">
                  {describirFormato({
                    formato: l.formato!, unidadesPorFormato: l.unidadesPorFormato!,
                    contenidoPorUnidad: l.contenidoPorUnidad!, unidadMedida: l.unidadMedidaFormato!,
                  })} · {l.nombreProveedor} · {formatearEuros(l.costePorUnidadBase!)} {porUnidad(l.unidadBase)}
                  {l.mermaPorcentaje > 0 && ` · merma ${formatearNumero(l.mermaPorcentaje)} %`}
                </span>
              ) : (
                <span className="etiqueta aviso">
                  ⚠ Sin precio todavía. <Link to="/precio">Apuntar precio</Link>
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


function FormularioIngrediente({ id }: { id: number }) {
  const productos = useProductos()
  const anadir = useAnadirIngrediente(id)
  const [idProducto, setIdProducto] = useState('')
  const [cantidad, setCantidad] = useState('')
  const [unidad, setUnidad] = useState<UnidadMedida>('G')
  const cantidadNum = parsearDecimal(cantidad, 3)
  const guardarUnidades = useUnidadesPorKilo()
  const [porKilo, setPorKilo] = useState('')
  const porKiloNum = parsearDecimal(porKilo, 2)
  // Se compra por kilo y aquí se cuenta por unidades: hace falta "de 1 kg salen N" (solo una vez).
  const producto = productos.data?.find((p) => p.id === Number(idProducto))
  const porPiezas = producto?.unidadBase === 'KG' && unidad === 'UNID'
  const faltaPorKilo = porPiezas && producto.unidadesPorKilo === null

  async function enviar(e: FormEvent) {
    e.preventDefault()
    if (faltaPorKilo) {
      if (porKiloNum === null || porKiloNum === 0) return
      try {
        await guardarUnidades.mutateAsync({ idProducto: producto.id, unidades: porKiloNum })
      } catch {
        return // el error se muestra junto al campo
      }
    }
    anadir.mutate(
      {
        idProducto: idProducto ? Number(idProducto) : (null as unknown as number),
        cantidad: cantidadNum as number,
        unidadMedida: unidad,
      },
      { onSuccess: () => { setIdProducto(''); setCantidad(''); setPorKilo('') } },
    )
  }

  return (
    <form onSubmit={enviar} className="tarjeta contenido" style={{ marginTop: 8 }} noValidate>
      <label className="campo">
        <span>Añadir ingrediente</span>
        <select value={idProducto} onChange={(e) => setIdProducto(e.target.value)}
          aria-invalid={errorDe(anadir.error, 'idProducto') ? true : undefined}>
          <option value="">Elige un producto…</option>
          <OpcionesAgrupadas items={productos.data?.slice().sort((a, b) => a.nombre.localeCompare(b.nombre, 'es')) ?? []}
            categoriaDe={(p) => p.categoria} valorDe={(p) => p.id} textoDe={(p) => p.nombre} />
        </select>
        {errorDe(anadir.error, 'idProducto') && <span className="error-campo">{errorDe(anadir.error, 'idProducto')}</span>}
      </label>
      <Campo etiqueta="Cantidad" inputMode="decimal" placeholder="25" value={cantidad}
        onChange={(e) => setCantidad(e.target.value)}
        error={cantidad && cantidadNum === null ? 'Cantidad no válida' : errorDe(anadir.error, 'cantidad')} />
      <Chips etiqueta="Unidad" opciones={OPCIONES_UNIDAD} valor={unidad} onCambio={setUnidad} />
      {faltaPorKilo && (
        <>
          <Campo etiqueta={`De 1 kg de ${producto.nombre}, ¿cuántas unidades salen?`} inputMode="decimal"
            placeholder="25" value={porKilo} onChange={(e) => setPorKilo(e.target.value)}
            error={porKilo && !porKiloNum ? 'Número no válido' : errorDe(guardarUnidades.error, 'unidadesPorKilo')} />
          <span className="secundario">
            Lo compras por kilo. Cuenta una bolsa: no importa que unas sean más grandes que otras. Solo se pregunta una vez.
          </span>
          {guardarUnidades.error && !errorDe(guardarUnidades.error, 'unidadesPorKilo') && (
            <MensajeError error={guardarUnidades.error} />
          )}
        </>
      )}
      {porPiezas && producto.unidadesPorKilo !== null && (
        <span className="secundario">De 1 kg salen {formatearNumero(producto.unidadesPorKilo)} unidades.</span>
      )}
      {anadir.error && !errorDe(anadir.error, 'idProducto') && !errorDe(anadir.error, 'cantidad') && (
        <MensajeError error={anadir.error} />
      )}
      <button className="boton" type="submit" disabled={anadir.isPending || guardarUnidades.isPending || (faltaPorKilo && !porKiloNum)}>＋ Añadir</button>
    </form>
  )
}

function PrecioVenta({ elaboracion, datos }: { elaboracion: Elaboracion; datos: Escandallo }) {
  const actualizar = useActualizarElaboracion(elaboracion.id)
  // Los inputs guardan TEXTO (lo que escribe el usuario, con coma); se convierte al guardar.
  const aTexto = (n: number | null) => (n === null ? '' : formatearNumero(n))
  const [precio, setPrecio] = useState(aTexto(elaboracion.precioVenta))
  const [objetivo, setObjetivo] = useState(aTexto(elaboracion.foodCostObjetivo))
  // El IVA de venta ya no se elige en pantalla (todo se muestra con IVA); se conserva el guardado.
  const idIva = elaboracion.idTipoIvaVenta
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
    <section className="tarjeta contenido" style={{ padding: 16 }} aria-label="Precio de venta">

      {/* Resultados primero: es lo que se viene a consultar */}
      {datos.precioSugerido !== null && (
        <p className="mensaje exito" style={{ margin: 0 }}>
          💡 Para que los ingredientes sean el {formatearNumero(datos.foodCostObjetivo!)} % del precio, ponlo en carta a{' '}
          <strong>{formatearEuros(datos.precioSugerido)}</strong>
        </p>
      )}
      {datos.margen !== null && (
        <div className={`mensaje ${foodCostBien ? 'exito' : 'aviso'}`}>
          {/* Resta simple con IVA: cuadra con las cifras que se ven (carta − coste). */}
          Vendiéndolo a {formatearEuros(datos.precioVenta!)} te quedan{' '}
          <strong>{formatearEuros(datos.margen)}</strong> por unidad
          {datos.foodCost !== null && (
            <div className="secundario">
              Los ingredientes son el {formatearNumero(datos.foodCost)} % del precio
              {foodCostBien ? ' ✓' : ' — es alto: revisa el precio o las cantidades'}
            </div>
          )}
        </div>
      )}

      <form onSubmit={guardar} className="contenido" style={{ padding: 0 }} noValidate>
        <Campo etiqueta="Nombre de la receta" value={nombre} maxLength={100}
          onChange={(e) => setNombre(e.target.value)} error={errorDe(actualizar.error, 'nombre')} />
        <div style={{ display: 'grid', gridTemplateColumns: 'minmax(0,1fr) minmax(0,1fr)', gap: 12 }}>
          <Campo etiqueta="Precio en carta (€)" inputMode="decimal" placeholder="2,50" value={precio}
            onChange={(e) => setPrecio(e.target.value)}
            error={precioNum === undefined ? 'No válido' : errorDe(actualizar.error, 'precioVenta')} />
          <Campo etiqueta="Coste objetivo (%)" inputMode="decimal" placeholder="30" value={objetivo}
            onChange={(e) => setObjetivo(e.target.value)}
            error={objetivoNum === undefined ? 'No válido' : errorDe(actualizar.error, 'foodCostObjetivo')} />
        </div>
        <MensajeError error={actualizar.error} />
        <button className="boton" type="submit"
          disabled={precioNum === undefined || objetivoNum === undefined || actualizar.isPending}>
          {actualizar.isPending ? 'Guardando…' : 'Guardar'}
        </button>
      </form>
    </section>
  )
}
