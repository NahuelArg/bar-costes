package com.barcostes.bar_costes.compras.infrastructure;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import com.barcostes.bar_costes.compras.application.RegistrarCompraService;
import com.barcostes.bar_costes.compras.domain.model.Albaran.Cabecera;
import com.barcostes.bar_costes.compras.domain.model.LineaAlbaran;
import com.barcostes.bar_costes.lectura.RegistroCompras;

/** Conecta la pantalla de leer ticket (módulo lectura) con el caso de uso de compras. */
@Component
class RegistroComprasAdapter implements RegistroCompras {

    private final RegistrarCompraService service;

    RegistroComprasAdapter(RegistrarCompraService service) {
        this.service = service;
    }

    @Override
    public void registrar(Compra compra) {
        List<LineaAlbaran> lineas = new ArrayList<>();
        for (Linea l : compra.lineas()) {
            lineas.add(new LineaAlbaran(lineas.size() + 1, l.descripcion(), l.idArticulo(), l.cantidad(), l.importe()));
        }
        service.registrar(new Cabecera(compra.idProveedor(), compra.numeroDocumento(), compra.fecha(), null), lineas);
    }
}
