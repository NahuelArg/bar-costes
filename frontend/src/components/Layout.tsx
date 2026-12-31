import { NavLink, Outlet } from 'react-router'

import { ES_DEMO } from '../config'

/**
 * Estructura común a todas las pantallas: el contenido de la ruta activa
 * (<Outlet />) y la barra de navegación inferior.
 *
 * NavLink añade la clase "active" al enlace de la ruta actual, que usamos en CSS
 * para resaltar la pestaña. aria-hidden en los iconos: son decorativos, el texto
 * ya dice lo que hace el botón.
 */
export function Layout() {
  return (
    <div className="app">
      {ES_DEMO && (
        <p className="aviso-demo">
          <strong>Demo</strong> · Datos inventados. Toca lo que quieras: se reinician cada noche.
        </p>
      )}
      <Outlet />
      <nav className="nav-inferior" aria-label="Navegación principal">
        <NavLink to="/inicio">
          <span className="icono" aria-hidden="true">🏠</span>
          Inicio
        </NavLink>
        <NavLink to="/comparar">
          <span className="icono" aria-hidden="true">⚖️</span>
          Comparar
        </NavLink>
        <NavLink to="/precio" className="nav-principal">
          <span className="icono" aria-hidden="true">＋</span>
          Precio
        </NavLink>
        <NavLink to="/recetas">
          <span className="icono" aria-hidden="true">🍢</span>
          Recetas
        </NavLink>
        <NavLink to="/catalogo">
          <span className="icono" aria-hidden="true">📦</span>
          Catálogo
        </NavLink>
      </nav>
    </div>
  )
}
