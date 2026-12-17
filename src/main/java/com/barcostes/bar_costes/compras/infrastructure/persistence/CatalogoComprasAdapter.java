package com.barcostes.bar_costes.compras.infrastructure.persistence;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.barcostes.bar_costes.catalogo.ArticuloRepository;
import com.barcostes.bar_costes.catalogo.ProveedorRepository;
import com.barcostes.bar_costes.compras.domain.port.CatalogoComprasPort;

/** Adaptador que responde al puerto usando los repositorios del módulo catalogo. */
@Component
class CatalogoComprasAdapter implements CatalogoComprasPort {

    private final ProveedorRepository proveedores;
    private final ArticuloRepository articulos;

    CatalogoComprasAdapter(ProveedorRepository proveedores, ArticuloRepository articulos) {
        this.proveedores = proveedores;
        this.articulos = articulos;
    }

    @Override
    public boolean existeProveedor(int idProveedor) {
        return proveedores.existsById(idProveedor);
    }

    @Override
    public Set<Integer> articulosInexistentes(Collection<Integer> idsArticulo) {
        Set<Integer> faltan = new HashSet<>(idsArticulo);
        // Una sola consulta (WHERE id IN ...) en vez de una por línea.
        articulos.findAllById(idsArticulo).forEach(a -> faltan.remove(a.getId()));
        return faltan;
    }
}
