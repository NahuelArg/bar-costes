package com.barcostes.bar_costes.compras.domain.port;

import com.barcostes.bar_costes.compras.domain.model.Albaran;

/**
 * Al confirmar, lo pagado pasa a la tabla precio, que es la que leen el comparador y el
 * escandallo. El albarán es la verdad; precio es una proyección (una copia derivada).
 */
public interface ProyeccionPreciosPort {

    /** @return cuántos precios se crearon o actualizaron */
    int proyectar(Albaran albaranConfirmado);
}
