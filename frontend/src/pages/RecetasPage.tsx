import { Ayuda } from '../components/Ayuda'
import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'

import { useCrearElaboracion, useElaboraciones, useTiposIva } from '../api/hooks'
import { Cabecera, Campo, Cargando, MensajeError, errorDe } from '../components/ui'
import { coincide, formatearEuros } from '../lib/formato'

/** Listado de elaboraciones (pintxos, platos) y alta de una nueva. */
export function RecetasPage() {
  const elaboraciones = useElaboraciones()
  const [busqueda, setBusqueda] = useState('')
  const [creando, setCreando] = useState(false)
  const lista = (elaboraciones.data ?? []).filter((e) => coincide(e.nombre, busqueda))

  return (
    <>
      <Cabecera titulo="Recetas" />
      <main className="contenido">
        <Ayuda>
          Una receta es algo que preparas y vendes (un pintxo, un plato). Le pones sus ingredientes
          con la cantidad que lleva y la app calcula <strong>cuánto te cuesta</strong> con los precios
          más baratos que has apuntado, <strong>a cuánto venderlo</strong> y <strong>cuánto ganas</strong>.
        </Ayuda>
        {creando ? (
          <div className="tarjeta">
            <FormularioNuevaReceta onCancelar={() => setCreando(false)} />
          </div>
        ) : (
          <button type="button" className="boton" onClick={() => setCreando(true)}>
            ＋ Nueva receta
          </button>
        )}

        <input type="search" placeholder="🔍 Buscar receta…" aria-label="Buscar receta"
          value={busqueda} onChange={(e) => setBusqueda(e.target.value)} />
        {elaboraciones.isPending && <Cargando />}
        <MensajeError error={elaboraciones.error} />
        {elaboraciones.isSuccess && lista.length === 0 && (
          <p className="vacio">Aún no hay recetas. Crea p. ej. «Pintxo de jamón».</p>
        )}
        <ul className="lista">
          {lista.map((e) => (
            <li key={e.id}>
              <Link className="fila-boton" to={`/recetas/${e.id}`}>
                <span className="principal">
                  <strong>{e.nombre}</strong>
                  <span className="secundario">
                    {e.precioVenta !== null ? `En carta: ${formatearEuros(e.precioVenta)}` : 'Sin precio de carta'}
                  </span>
                </span>
                <span aria-hidden="true">›</span>
              </Link>
            </li>
          ))}
        </ul>
      </main>
    </>
  )
}

function FormularioNuevaReceta({ onCancelar }: { onCancelar: () => void }) {
  const navigate = useNavigate()
  const tiposIva = useTiposIva()
  const crear = useCrearElaboracion()
  const [nombre, setNombre] = useState('')
  // El backend pide un IVA de venta: usamos el 10 % de hostelería sin preguntarlo
  // (todos los cálculos se muestran con IVA y ya no dependen de él).
  const ivaElegido = tiposIva.data?.find((t) => t.porcentaje === 10)?.id ?? tiposIva.data?.[0]?.id

  function enviar(e: FormEvent) {
    e.preventDefault()
    crear.mutate(
      { nombre, idTipoIvaVenta: ivaElegido as number, precioVenta: null, foodCostObjetivo: null },
      // Tras crearla, vamos directos a su pantalla para añadir ingredientes.
      { onSuccess: (nueva) => navigate(`/recetas/${nueva.id}`) },
    )
  }

  return (
    <form onSubmit={enviar} className="contenido" style={{ padding: 0 }} noValidate>
      <Campo etiqueta="Nombre" placeholder="Pintxo de jamón" value={nombre} maxLength={100} autoFocus
        onChange={(e) => setNombre(e.target.value)} error={errorDe(crear.error, 'nombre')} />
      {crear.error && !errorDe(crear.error, 'nombre') && <MensajeError error={crear.error} />}
      <button className="boton" type="submit" disabled={crear.isPending || ivaElegido === undefined}>Crear receta</button>
      <button className="boton secundario-btn" type="button" onClick={onCancelar}>Cancelar</button>
    </form>
  )
}
