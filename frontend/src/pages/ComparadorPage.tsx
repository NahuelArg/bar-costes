import { Ayuda } from '../components/Ayuda'
import { Bloque, GruposPlegables } from '../components/Agrupado'
import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'

import { useComparador, useProductos } from '../api/hooks'
import type { FilaComparador } from '../api/types'
import { ConfiguracionRaciones, FormularioUnidadesPorKilo } from '../components/ConfiguracionRaciones'
import { Cabecera, Cargando, MensajeError } from '../components/ui'
import { DIAS_AVISO_PRECIO } from '../config'
import {
  coincide, describirFormato, diasEntre, formatearEuros, formatearNumero, textoAntiguedad,
} from '../lib/formato'
import { cantidadConUnidad, formatearFecha, porUnidad, tituloPorUnidad } from '../lib/textos'

/**
 * Pantalla 1: Comparador.
 *  - Sin producto en la URL (/comparar): buscador de productos.
 *  - Con producto (/comparar/18): ofertas de cada proveedor, la más barata resaltada.
 *
 * El producto elegido vive en la URL (useParams) y no en un useState: así el botón
 * "atrás" del móvil vuelve al buscador, que es lo que el usuario espera.
 */
export function ComparadorPage() {
  const { idProducto } = useParams()
  return idProducto ? <Ofertas idProducto={Number(idProducto)} /> : <BuscadorProductos />
}

function BuscadorProductos() {
  const productos = useProductos()
  const [busqueda, setBusqueda] = useState('')

  // Estado derivado (derived state): la lista filtrada se calcula en cada render
  // a partir de los datos y la búsqueda; no se guarda en otro useState.
  const filtrados = (productos.data ?? [])
    .filter((p) => coincide(p.nombre, busqueda))
    .sort((a, b) => a.nombre.localeCompare(b.nombre, 'es'))

  return (
    <>
      <Cabecera titulo="Comparar precios" />
      <main className="contenido">
        <Ayuda>
          Elige un producto y verás <strong>todos los sitios donde lo has comprado</strong>, del más
          barato al más caro, con el precio por kilo, litro o unidad (así se comparan cajas y botellas
          de tamaños distintos). El más barato sale en verde. Si un precio tiene más de un mes,
          sale el aviso «Precio antiguo»: conviene volver a apuntarlo.
        </Ayuda>
        <label className="campo">
          <span className="solo-lector">Buscar producto</span>
          <input
            type="search"
            placeholder="🔍 Buscar producto…"
            value={busqueda}
            onChange={(e) => setBusqueda(e.target.value)}
            enterKeyHint="search" // el botón "intro" del teclado del móvil muestra "Buscar"
          />
        </label>

        {productos.isPending && <Cargando />}
        <MensajeError error={productos.error} />

        {productos.isSuccess && filtrados.length === 0 && (
          <p className="vacio">
            {busqueda ? 'Ningún producto coincide.' : 'Aún no hay productos.'}{' '}
            <Link to="/catalogo/productos">Crear producto</Link>
          </p>
        )}

        <GruposPlegables
          items={filtrados}
          categoriaDe={(p) => p.categoria}
          claveDe={(p) => p.id}
          abiertos={busqueda ? true : undefined}
          renderItem={(p) => (
            <Link className="fila-boton" to={`/comparar/${p.id}`}>
              <strong>{p.nombre}</strong>
              <span aria-hidden="true">›</span>
            </Link>
          )}
        />
      </main>
    </>
  )
}

function Ofertas({ idProducto }: { idProducto: number }) {
  const navigate = useNavigate()
  const comparador = useComparador(idProducto)
  const datos = comparador.data
  const producto = useProductos().data?.find((p) => p.id === idProducto)
  // "De 1 kg salen…" se ofrece si se compra por kilo, o si aún no se ha comprado y puede serlo.
  const puedeIrPorKilo = producto !== undefined && (producto.unidadBase === null || producto.unidadBase === 'KG'
    || (producto.unidadBase === 'UNID' && datos?.filas.length === 0))

  // Agrupamos por unidad base (KG, L, UNID): solo se comparan costes de la misma unidad.
  // El backend ya envía las filas ordenadas por unidad y de más barata a más cara.
  const grupos = new Map<string, FilaComparador[]>()
  for (const fila of datos?.filas ?? []) {
    grupos.set(fila.unidadBase, [...(grupos.get(fila.unidadBase) ?? []), fila])
  }

  return (
    <>
      <Cabecera
        titulo={datos?.nombreProducto ?? 'Comparador'}
        accion={
          <button className="boton-cabecera" onClick={() => navigate('/comparar')}>
            Cambiar
          </button>
        }
      />
      <main className="contenido">
        {comparador.isPending && <Cargando />}
        <MensajeError error={comparador.error} />

        {datos && datos.filas.length === 0 && (
          <div className="tarjeta vacio">
            <p>Este producto aún no tiene precios vigentes.</p>
            {/* Pasamos el producto: el alta de precio mostrará solo sus artículos o,
                si no tiene ninguno, abrirá directamente el formulario para crearlo. */}
            <Link className="boton" to={`/precio?producto=${datos.idProducto}`}>Añadir precio</Link>
          </div>
        )}

        {datos && datos.filas.length > 0 && (
        <Bloque numero={1} titulo="¿Dónde es más barato?"
          ayuda="De más barato a más caro, por kilo, litro, unidad o metro. El más barato va en verde.">
        {[...grupos.entries()].map(([unidad, filas]) => (
          <section key={unidad} aria-label={tituloPorUnidad(unidad as FilaComparador['unidadBase'])}>
            {grupos.size > 1 && <h2 className="titulo-grupo">{tituloPorUnidad(unidad as FilaComparador['unidadBase'])}</h2>}
            <ul className="lista">
              {filas.map((f) => (
                <li key={`${f.idArticulo}-${f.idProveedor}`}>
                  <TarjetaOferta fila={f} hoy={datos!.fechaReferencia} merma={datos!.mermaPorcentaje} />
                </li>
              ))}
            </ul>
          </section>
        ))}

        {datos && datos.filas.length > 0 && (
          <>
            {/* "+ Precio" de cada tarjeta repite ESE formato y proveedor. Para comparar hace
                falta poder meter otro proveedor u otro formato (pack de 4 vs pack de 6). */}
            <Link className="boton" to={`/precio?producto=${datos.idProducto}`}>
              ＋ Otro proveedor u otro formato
            </Link>
            <p className="secundario">
              Todos los precios llevan el IVA incluido. Actualizado a {formatearFecha(datos.fechaReferencia)}.
            </p>
          </>
        )}
        </Bloque>
        )}

        {/* Sin "key" ligado a la merma: si no, al guardarla el panel se volvería a montar
            (y se cerraría) justo cuando el usuario sigue configurando raciones. */}
        {datos && (
          <Bloque numero={datos.filas.length > 0 ? 2 : undefined} titulo="¿Cómo lo sirves?"
            ayuda="Cañas, copas, lonchas… y cuánto se pierde. Así se calcula el coste de cada ración.">
            {puedeIrPorKilo && (
              <FormularioUnidadesPorKilo idProducto={datos.idProducto} unidades={datos.unidadesPorKilo}
                precioKilo={datos.filas.find((f) => f.unidadBase === 'KG')?.costePorUnidadBaseConIva ?? null} />
            )}
            <ConfiguracionRaciones idProducto={datos.idProducto} merma={datos.mermaPorcentaje} />
          </Bloque>
        )}
      </main>
    </>
  )
}

function TarjetaOferta({ fila, hoy, merma }: { fila: FilaComparador; hoy: string; merma: number }) {
  const dias = diasEntre(fila.fechaPrecio, hoy)
  const antiguo = dias > DIAS_AVISO_PRECIO

  // Enlace a "alta rápida" con artículo y proveedor ya elegidos por la URL:
  // actualizar este precio = escribir el importe y pulsar Guardar.
  const urlActualizar = `/precio?articulo=${fila.idArticulo}&proveedor=${fila.idProveedor}`

  return (
    <article className={`tarjeta oferta ${fila.masBarato ? 'barata' : ''}`}>
      <div className="principal">
        <span className="proveedor">{fila.nombreProveedor}</span>
        <span className="secundario">
          {describirFormato(fila)} · pagado {formatearEuros(fila.importe)}
        </span>
        <span className="secundario">Precio de {textoAntiguedad(dias)}</span>
        <span style={{ display: 'flex', flexWrap: 'wrap', gap: 6, marginTop: 4 }}>
          {fila.masBarato && <span className="etiqueta barata">★ Más barato</span>}
          {antiguo && (
            <span className="etiqueta aviso" title={`Más de ${DIAS_AVISO_PRECIO} días`}>
              ⚠ Precio antiguo
            </span>
          )}
        </span>
      </div>
      <div className="coste">
        {/* Solo cifras CON IVA: es lo que se paga de verdad y lo que entiende cualquiera. */}
        <strong>{formatearEuros(fila.costePorUnidadBaseConIva)}</strong>
        <span className="secundario">{porUnidad(fila.unidadBase)}</span>
        {fila.costePorUnidadSueltaConIva !== null && (
          <div className="secundario"><strong style={{ fontSize: 'inherit' }}>{formatearEuros(fila.costePorUnidadSueltaConIva)}</strong> la unidad</div>
        )}
      </div>
      {fila.raciones.length > 0 && (
        <div className="rendimiento">
          {merma > 0 && (
            <span className="secundario">
              Merma {formatearNumero(merma)} %: se pierden {cantidadConUnidad(fila.cantidadMermada, fila.unidadBase)}{' '}
              de {cantidadConUnidad(fila.cantidadFormato, fila.unidadBase)}
            </span>
          )}
          {fila.raciones.map((r) => (
            <div key={r.nombre} className="fila-rendimiento">
              <span>
                <strong>{r.nombre}</strong>{' '}
                <span className="secundario">{cantidadConUnidad(r.cantidad, r.unidadMedida)}</span>
              </span>
              <span className="cifras">
                <strong>{r.racionesPorFormato}</strong> × <strong>{formatearEuros(r.costePorRacionConIva)}</strong>
                <span className="secundario"> cada una</span>
              </span>
            </div>
          ))}
        </div>
      )}
      <div className="acciones botones-dos">
        <Link className="boton secundario-btn" to={urlActualizar}>
          ＋ Precio
        </Link>
        {/* Historial: ver, corregir o borrar los precios de este artículo en este proveedor */}
        <Link className="boton secundario-btn" to={`/precios?articulo=${fila.idArticulo}&proveedor=${fila.idProveedor}`}>
          Historial
        </Link>
      </div>
    </article>
  )
}
