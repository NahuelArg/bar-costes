package com.barcostes.bar_costes.compras.domain.port;

import java.util.Collection;
import java.util.Set;

/** Lo que compras necesita saber del catálogo para confirmar. Solo ids: compras no usa las entidades de catalogo. */
public interface CatalogoComprasPort {

    boolean existeProveedor(int idProveedor);

    /** De los ids recibidos, los que NO existen en el catálogo. */
    Set<Integer> articulosInexistentes(Collection<Integer> idsArticulo);
}
