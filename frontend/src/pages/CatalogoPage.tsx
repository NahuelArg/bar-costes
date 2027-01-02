import { Ayuda } from '../components/Ayuda'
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
        <Ayuda>
          <strong>Productos</strong>: lo que usas (Cerveza, Jamón), con el último precio pagado (IVA
          incluido). <strong>Proveedores</strong>: dónde
          compras (Makro, Mercadona). <strong>Formatos</strong>: cómo viene cada producto cuando lo
          compras (Caja de 24 botellines, Barril de 50 L). Toca ✎ para corregir o borrar algo.
        </Ayuda>
        <nav className="pestanas" aria-label="Secciones del catálogo">
          <NavLink to="productos">Productos</NavLink>
          <NavLink to="proveedores">Proveedores</NavLink>
          <NavLink to="articulos">Formatos</NavLink>
        </nav>
        <Outlet />
      </main>
    </>
  )
}
