import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'

import { useBorrarProducto, useCrearProducto, useEditarProducto, useProductos, useTiposIva, useUltimosPrecios } from '../api/hooks'
import type { CategoriaProducto, Producto, UltimoPrecio } from '../api/types'
import { GruposPlegables } from '../components/Agrupado'
import { BotonBorrar, FilaEditable } from '../components/Editable'
import { Campo, Cargando, Chips, MensajeError, errorDe } from '../components/ui'
import { coincide, describirFormato, formatearEuros } from '../lib/formato'
import { CATEGORIAS, formatearFecha, porUnidad } from '../lib/textos'
import { SeccionCatalogo } from './SeccionCatalogo'

export function ProductosPage() {
  const productos = useProductos()
  const ultimosPrecios = useUltimosPrecios()
  // Map idProducto -> precio: buscar en un Map es inmediato; un find() por fila, no.
  const precioDe = new Map(ultimosPrecios.data?.map((u) => [u.idProducto, u]))
  const [busqueda, setBusqueda] = useState('')
  const lista = (productos.data ?? [])
    .filter((p) => coincide(p.nombre, busqueda))
    .sort((a, b) => a.nombre.localeCompare(b.nombre, 'es'))

  return (
    <SeccionCatalogo textoNuevo="Nuevo producto" formulario={(cerrar) => <FormularioProducto onHecho={cerrar} />}>
      <input type="search" placeholder="🔍 Buscar producto…" aria-label="Buscar producto"
        value={busqueda} onChange={(e) => setBusqueda(e.target.value)} />
      {productos.isPending && <Cargando />}
      <MensajeError error={productos.error ?? ultimosPrecios.error} />
      {productos.isSuccess && lista.length === 0 && <p className="vacio">No hay productos.</p>}
      {/* Agrupados por categoría: secciones plegables en lugar de una lista larga. */}
      <GruposPlegables
        items={lista}
        categoriaDe={(p) => p.categoria}
        claveDe={(p) => p.id}
        abiertos={busqueda ? true : undefined}
        renderItem={(p) => (
            <FilaEditable etiqueta={p.nombre} editor={(cerrar) => <FormularioProducto inicial={p} onHecho={cerrar} />}>
              {/* Tocar el producto lleva a su comparador; el ✎ de la derecha lo edita. */}
              <Link className="fila-boton" to={`/comparar/${p.id}`}>
                <span className="principal">
                  <strong>{p.nombre}</strong>
                  <OrigenPrecio ultimo={precioDe.get(p.id)} />
                  <span className="secundario">
                    IVA {p.ivaPorcentaje} %{p.mermaPorcentaje > 0 && ` · merma ${p.mermaPorcentaje} %`}
                  </span>
                </span>
                {/* "Sin precio" solo cuando se sabe: no mientras carga ni si falló. */}
                {ultimosPrecios.isSuccess && <PrecioCompra ultimo={precioDe.get(p.id)} />}
              </Link>
            </FilaEditable>
        )}
      />
    </SeccionCatalogo>
  )
}

/** De dónde sale el precio: proveedor y, debajo, el formato ("Caja 24 × 330 ml"). */
function OrigenPrecio({ ultimo }: { ultimo?: UltimoPrecio }) {
  if (!ultimo) return null
  return (
    <>
      <span className="secundario">{ultimo.nombreProveedor}</span>
      <span className="secundario">{describirFormato(ultimo)}</span>
    </>
  )
}

/** Lo último pagado por el formato, a cuánto sale el kilo, litro o unidad, y la fecha. Con IVA. */
function PrecioCompra({ ultimo }: { ultimo?: UltimoPrecio }) {
  if (!ultimo) return <span className="secundario precio-compra">Sin precio</span>
  return (
    <span className="lado-derecho precio-compra">
      <strong className="coste-linea">{formatearEuros(ultimo.importe)}</strong>
      <span className="secundario">
        {formatearEuros(ultimo.costePorUnidadBaseConIva)} {porUnidad(ultimo.unidadBase)}
      </span>
      <span className="secundario">{formatearFecha(ultimo.fecha)}</span>
    </span>
  )
}

/**
 * Un mismo formulario para CREAR (sin "inicial") y EDITAR (con "inicial").
 * Evita mantener dos formularios casi idénticos.
 */
function FormularioProducto({ inicial, onHecho }: { inicial?: Producto; onHecho: () => void }) {
  const tiposIva = useTiposIva()
  const crear = useCrearProducto()
  const editar = useEditarProducto()
  const borrar = useBorrarProducto()
  const mutacion = inicial ? editar : crear // la que está en uso, para leer su error/estado

  const [nombre, setNombre] = useState(inicial?.nombre ?? '')
  const [idTipoIva, setIdTipoIva] = useState<number>()
  const [categoria, setCategoria] = useState<CategoriaProducto>(inicial?.categoria ?? 'OTROS')
  // El producto trae el porcentaje, no el id del tipo de IVA: lo buscamos en la lista.
  const ivaElegido = idTipoIva ?? tiposIva.data?.find((t) => t.porcentaje === inicial?.ivaPorcentaje)?.id

  function enviar(e: FormEvent) {
    e.preventDefault()
    const datos = { nombre, idTipoIva: ivaElegido as number, categoria }
    if (inicial) editar.mutate({ id: inicial.id, datos }, { onSuccess: onHecho })
    else crear.mutate(datos, { onSuccess: onHecho })
  }

  return (
    <div className="contenido" style={{ padding: 0 }}>
      <form onSubmit={enviar} className="contenido" style={{ padding: 0 }} noValidate>
        <Campo etiqueta="Nombre" value={nombre} onChange={(e) => setNombre(e.target.value)}
          maxLength={100} autoFocus={!inicial} error={errorDe(mutacion.error, 'nombre')} />
        <label className="campo">
          <span>Categoría</span>
          <select value={categoria} onChange={(e) => setCategoria(e.target.value as CategoriaProducto)}>
            {CATEGORIAS.map((c) => <option key={c.valor} value={c.valor}>{c.icono} {c.texto}</option>)}
          </select>
        </label>
        {tiposIva.data && (
          <Chips etiqueta="IVA de compra" valor={ivaElegido} onCambio={setIdTipoIva}
            opciones={tiposIva.data.map((t) => ({ valor: t.id, texto: `${t.porcentaje} %` }))}
            error={errorDe(mutacion.error, 'idTipoIva')} />
        )}
        {mutacion.error && !errorDe(mutacion.error, 'nombre') && <MensajeError error={mutacion.error} />}
        <button className="boton" type="submit" disabled={mutacion.isPending}>
          {mutacion.isPending ? 'Guardando…' : inicial ? 'Guardar cambios' : 'Crear producto'}
        </button>
      </form>
      {/* El borrado va FUERA del <form>: es otra acción, no un envío del formulario. */}
      {inicial && (
        <BotonBorrar id={inicial.id} nombre={inicial.nombre} mutacion={borrar} onBorrado={onHecho}
          aviso="También se borrarán sus formatos de compra y todos sus precios." />
      )}
    </div>
  )
}
