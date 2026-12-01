import { NavLink, Outlet } from 'react-router'
import { Cabecera } from '../components/ui'

/**
 * Contenedor del catálogo con pestañas. Las pestañas son rutas anidadas (nested
 * routes): /catalogo/productos, /catalogo/proveedores, /catalogo/articulos.
 * <Outlet /> pinta la pestaña activa.
 */
export function CatalogoPage() {
  return (
    <>
      <Cabecera titulo="Catálogo" />
      <main className="contenido">
        <nav className="pestanas" aria-label="Secciones del catálogo">
          <NavLink to="productos">Productos</NavLink>
          <NavLink to="proveedores">Proveedores</NavLink>
          <NavLink to="articulos">Artículos</NavLink>
        </nav>
        <Outlet />
      </main>
    </>
  )
}
