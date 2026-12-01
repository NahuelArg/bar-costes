import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'

import { useCrearElaboracion, useElaboraciones, useTiposIva } from '../api/hooks'
import { Cabecera, Campo, Cargando, Chips, MensajeError, errorDe } from '../components/ui'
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
  // IVA de venta: por defecto el 10 % (hostelería), si existe en la tabla.
  const iva10 = tiposIva.data?.find((t) => t.porcentaje === 10)?.id
  const [idIva, setIdIva] = useState<number>()
  const ivaElegido = idIva ?? iva10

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
      {tiposIva.data && (
        <Chips etiqueta="IVA de venta" valor={ivaElegido} onCambio={setIdIva}
          opciones={tiposIva.data.map((t) => ({ valor: t.id, texto: `${t.porcentaje} %` }))}
          error={errorDe(crear.error, 'idTipoIvaVenta')} />
      )}
      {crear.error && !errorDe(crear.error, 'nombre') && <MensajeError error={crear.error} />}
      <button className="boton" type="submit" disabled={crear.isPending}>Crear receta</button>
      <button className="boton secundario-btn" type="button" onClick={onCancelar}>Cancelar</button>
    </form>
  )
}
