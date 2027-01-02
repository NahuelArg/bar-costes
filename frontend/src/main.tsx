// Punto de entrada de la aplicación React.
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { createBrowserRouter, Navigate, RouterProvider } from 'react-router'

import './styles.css'
import { Layout } from './components/Layout'
import { ComparadorPage } from './pages/ComparadorPage'
import { AltaPrecioPage } from './pages/AltaPrecioPage'
import { CatalogoPage } from './pages/CatalogoPage'
import { ProductosPage } from './pages/ProductosPage'
import { ProveedoresPage } from './pages/ProveedoresPage'
import { ArticulosPage } from './pages/ArticulosPage'
import { RecetasPage } from './pages/RecetasPage'
import { RecetaPage } from './pages/RecetaPage'
import { HistorialPreciosPage } from './pages/HistorialPreciosPage'
import { InicioPage } from './pages/InicioPage'
import { LeerTicketPage } from './pages/LeerTicketPage'
import { ComprasPage } from './pages/ComprasPage'

// Caché compartida de TanStack Query para toda la app.
const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000, // durante 30 s los datos se consideran frescos: no se repiten peticiones
      retry: 1,
    },
  },
})

// Rutas (routing): cada URL muestra una pantalla. Guardar el estado en la URL
// (p. ej. /comparar/18) hace que el botón "atrás" del móvil funcione y que se
// pueda compartir o recargar la pantalla sin perder dónde estabas.
const router = createBrowserRouter([
  {
    element: <Layout />,
    children: [
      { index: true, element: <Navigate to="/inicio" replace /> },
      { path: 'inicio', element: <InicioPage /> },
      { path: 'comparar', element: <ComparadorPage /> },
      { path: 'comparar/:idProducto', element: <ComparadorPage /> },
      { path: 'precio', element: <AltaPrecioPage /> },
      { path: 'leer', element: <LeerTicketPage /> },
      { path: 'compras', element: <ComprasPage /> },
      { path: 'precios', element: <HistorialPreciosPage /> },
      { path: 'recetas', element: <RecetasPage /> },
      { path: 'recetas/:id', element: <RecetaPage /> },
      {
        path: 'catalogo',
        element: <CatalogoPage />,
        children: [
          { index: true, element: <Navigate to="productos" replace /> },
          { path: 'productos', element: <ProductosPage /> },
          { path: 'proveedores', element: <ProveedoresPage /> },
          { path: 'articulos', element: <ArticulosPage /> },
        ],
      },
    ],
  },
])

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
    </QueryClientProvider>
  </StrictMode>,
)
