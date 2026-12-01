import { Link } from 'react-router'

import { useArticulos, useProductos, useProveedores } from '../api/hooks'
import { Cabecera } from '../components/ui'

/**
 * Pantalla de inicio: en vez de menús técnicos, las 4 cosas que se pueden hacer,
 * escritas como las diría el usuario. Si la app está vacía, muestra los primeros pasos.
 */
export function InicioPage() {
  const productos = useProductos()
  const proveedores = useProveedores()
  const articulos = useArticulos()
  const vacia =
    productos.isSuccess && proveedores.isSuccess && articulos.isSuccess &&
    (productos.data.length === 0 || proveedores.data.length === 0 || articulos.data.length === 0)

  return (
    <>
      <Cabecera titulo="Bar Costes" />
      <main className="contenido">
        <h2 className="saludo">¿Qué quieres hacer?</h2>

        {vacia && (
          <div className="mensaje aviso">
            <strong>Para empezar:</strong>
            <ol className="pasos">
              <li>En <Link to="/catalogo/proveedores">Catálogo → Proveedores</Link>, añade dónde compras (Makro, Mercadona…).</li>
              <li>En <Link to="/catalogo/productos">Catálogo → Productos</Link>, añade lo que compras (Cerveza, Jamón…).</li>
              <li>Pulsa <Link to="/precio">Apuntar lo que he pagado</Link> con un ticket en la mano.</li>
            </ol>
          </div>
        )}

        <nav className="accesos" aria-label="Acciones principales">
          <Link to="/precio" className="acceso principal-acceso">
            <span className="acceso-icono" aria-hidden="true">🧾</span>
            <span>
              <strong>Apuntar lo que he pagado</strong>
              <span className="secundario">Con el ticket o la factura en la mano</span>
            </span>
          </Link>
          <Link to="/comparar" className="acceso">
            <span className="acceso-icono" aria-hidden="true">⚖️</span>
            <span>
              <strong>¿Dónde es más barato?</strong>
              <span className="secundario">Compara proveedores producto a producto</span>
            </span>
          </Link>
          <Link to="/recetas" className="acceso">
            <span className="acceso-icono" aria-hidden="true">🍢</span>
            <span>
              <strong>¿Cuánto me cuesta un plato?</strong>
              <span className="secundario">Pintxos y platos: coste, precio y ganancia</span>
            </span>
          </Link>
          <Link to="/catalogo" className="acceso">
            <span className="acceso-icono" aria-hidden="true">📦</span>
            <span>
              <strong>Productos y proveedores</strong>
              <span className="secundario">Añadir, corregir o borrar</span>
            </span>
          </Link>
        </nav>

        <p className="secundario" style={{ textAlign: 'center' }}>
          Todos los importes de la app llevan el IVA incluido.
        </p>
      </main>
    </>
  )
}
