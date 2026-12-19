import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { OpcionesAgrupadas } from './Agrupado'

import { useBorrarArticulo, useCrearArticulo, useEditarArticulo, useProductos } from '../api/hooks'
import type { Articulo, UnidadMedida } from '../api/types'
import { parsearDecimal } from '../lib/formato'
import { BotonBorrar } from './Editable'
import { Campo, Chips, MensajeError, errorDe } from './ui'
import { OPCIONES_UNIDAD } from '../lib/textos'


/**
 * Formulario de alta de artículo. Se usa en dos sitios (catálogo y alta rápida
 * de precio), por eso es un componente aparte: escribir una vez, reutilizar (DRY).
 *
 * onCreado es una "prop de callback": el componente padre decide qué hacer con
 * el artículo creado (en el alta de precio, seleccionarlo automáticamente).
 *
 * Inputs "controlados" (controlled inputs): el valor de cada campo vive en el
 * estado de React (useState) y el input solo lo muestra.
 */
export function FormularioArticulo({
  onCreado,
  idProductoInicial,
  inicial,
}: {
  onCreado: (a: Articulo) => void
  idProductoInicial?: number // si se llega desde un producto concreto, viene ya elegido
  inicial?: Articulo // si viene, el formulario EDITA ese artículo en lugar de crear uno
}) {
  const productos = useProductos()
  const crear = useCrearArticulo()
  const editar = useEditarArticulo()
  const borrar = useBorrarArticulo()
  const mutacion = inicial ? editar : crear // la que está en uso (para su error y estado)

  const productoInicial = inicial?.idProducto ?? idProductoInicial
  const [idProducto, setIdProducto] = useState(productoInicial ? String(productoInicial) : '')
  const [formato, setFormato] = useState(inicial?.formato ?? '')
  const [unidades, setUnidades] = useState(String(inicial?.unidadesPorFormato ?? 1))
  // Los números se muestran con coma decimal (formato español) para poder editarlos.
  const [contenido, setContenido] = useState(inicial ? String(inicial.contenidoPorUnidad).replace('.', ',') : '')
  const [unidad, setUnidad] = useState<UnidadMedida | undefined>(inicial?.unidadMedida)
  const [erroresLocales, setErroresLocales] = useState<Record<string, string>>({})

  function enviar(e: FormEvent) {
    e.preventDefault() // evita que el navegador recargue la página al enviar el form

    // Validación local SOLO de lo que el backend no puede entender (texto que no es
    // un número). El resto de reglas las valida el backend: una sola fuente de verdad.
    const contenidoNum = parsearDecimal(contenido, 3)
    const unidadesNum = parsearDecimal(unidades, 0)
    const errores: Record<string, string> = {}
    if (contenido && contenidoNum === null) errores.contenidoPorUnidad = 'número no válido (máx. 3 decimales)'
    if (unidades && unidadesNum === null) errores.unidadesPorFormato = 'número entero no válido'
    setErroresLocales(errores)
    if (Object.keys(errores).length > 0) return

    const datos = {
        // Los campos vacíos se envían como null: el backend responde "es obligatorio".
        idProducto: idProducto ? Number(idProducto) : (null as unknown as number),
        formato,
        unidadesPorFormato: unidadesNum as number,
        contenidoPorUnidad: contenidoNum as number,
        unidadMedida: unidad as UnidadMedida,
    }
    if (inicial) editar.mutate({ id: inicial.id, datos }, { onSuccess: onCreado })
    else crear.mutate(datos, { onSuccess: onCreado })
  }

  // Error de un campo: primero el local, si no, el que devolvió el backend.
  const err = (campo: string) => erroresLocales[campo] ?? errorDe(mutacion.error, campo)

  return (
    <form onSubmit={enviar} className="contenido" style={{ padding: 0 }} noValidate>
      <label className="campo">
        <span>Producto</span>
        {/* <select> nativo: en el móvil abre el selector del sistema, cómodo con muchas opciones. */}
        <select
          value={idProducto}
          onChange={(e) => setIdProducto(e.target.value)}
          aria-invalid={err('idProducto') ? true : undefined}
        >
          <option value="">Elige un producto…</option>
          <OpcionesAgrupadas items={productos.data?.slice().sort((a, b) => a.nombre.localeCompare(b.nombre, 'es')) ?? []}
            categoriaDe={(p) => p.categoria} valorDe={(p) => p.id} textoDe={(p) => p.nombre} />
        </select>
        {err('idProducto') && <span className="error-campo">{err('idProducto')}</span>}
      </label>

      <Campo
        etiqueta="Envase"
        placeholder="Pieza, Caja, Sobre, Barril…"
        value={formato}
        onChange={(e) => setFormato(e.target.value)}
        maxLength={30}
        error={err('formato')}
      />

      {/* Dos campos en la misma fila: grid con minmax(0, 1fr) para que se encojan
          en 360 px en lugar de desbordar. */}
      <div style={{ display: 'grid', gridTemplateColumns: 'minmax(0,1fr) minmax(0,1fr)', gap: 12 }}>
        <Campo
          etiqueta="¿Cuántas trae?"
          inputMode="numeric" // teclado numérico en el móvil
          value={unidades}
          onChange={(e) => setUnidades(e.target.value)}
          error={err('unidadesPorFormato')}
        />
        <Campo
          etiqueta="Contenido de cada una"
          inputMode="decimal" // teclado numérico con coma decimal
          placeholder="330"
          value={contenido}
          onChange={(e) => setContenido(e.target.value)}
          error={err('contenidoPorUnidad')}
        />
      </div>

      <Chips etiqueta="Unidad" opciones={OPCIONES_UNIDAD} valor={unidad} onCambio={setUnidad} error={err('unidadMedida')} />

      <MensajeError error={mutacion.error} />
      <button className="boton" type="submit" disabled={mutacion.isPending}>
        {mutacion.isPending ? 'Guardando…' : inicial ? 'Guardar cambios' : 'Crear formato'}
      </button>
      {/* type="button" en BotonBorrar: no envía este formulario. */}
      {inicial && (
        <>
          {/* Los precios de este formato se corrigen o borran en su historial. */}
          <Link className="boton secundario-btn" to={`/precios?articulo=${inicial.id}`}>
            Ver, corregir o borrar sus precios
          </Link>
          <BotonBorrar id={inicial.id} nombre={`${inicial.nombreProducto} · ${inicial.formato}`}
            aviso="También se borrarán todos sus precios."
            mutacion={borrar} onBorrado={() => onCreado(inicial)} />
        </>
      )}
    </form>
  )
}
