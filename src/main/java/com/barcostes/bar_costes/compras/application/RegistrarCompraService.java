package com.barcostes.bar_costes.compras.application;

import java.time.Clock;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.barcostes.bar_costes.compras.domain.model.Albaran;
import com.barcostes.bar_costes.compras.domain.model.Albaran.Cabecera;
import com.barcostes.bar_costes.compras.domain.model.LineaAlbaran;
import com.barcostes.bar_costes.compras.domain.port.AlbaranRepositoryPort;
import com.barcostes.bar_costes.compras.domain.port.ProyeccionPreciosPort;
import com.barcostes.bar_costes.shared.domain.ReglaDeNegocioException;

/**
 * Caso de uso: registrar de una vez una compra que la persona YA ha revisado en la pantalla de
 * leer ticket. Pasa por el mismo dominio (borrador -> confirmar) que /api/albaranes.
 *
 * Está separado de AlbaranService porque aquel necesita el lector de IA y este no.
 */
@Service
public class RegistrarCompraService {

    private final AlbaranRepositoryPort albaranes;
    private final ProyeccionPreciosPort precios;
    private final Clock clock;

    public RegistrarCompraService(AlbaranRepositoryPort albaranes, ProyeccionPreciosPort precios, Clock clock) {
        this.albaranes = albaranes;
        this.precios = precios;
        this.clock = clock;
    }

    @Transactional
    public Albaran registrar(Cabecera cabecera, List<LineaAlbaran> lineas) {
        Albaran compra = Albaran.nuevoBorrador(cabecera, lineas);
        compra.confirmar(clock.instant());
        rechazarSiYaEstaGuardada(compra);
        Albaran guardada = albaranes.guardar(compra);
        precios.proyectar(guardada);
        return guardada;
    }

    /**
     * Subir dos veces el mismo ticket contaría el gasto dos veces. Con número de documento se
     * reconoce por el número; sin él, por proveedor + día + mismas líneas.
     */
    private void rechazarSiYaEstaGuardada(Albaran compra) {
        Cabecera c = compra.getCabecera();
        if (c.numeroDocumento() != null) {
            if (albaranes.existeDocumento(c.idProveedor(), c.numeroDocumento())) {
                throw new ReglaDeNegocioException("El documento " + c.numeroDocumento()
                        + " de este proveedor ya está guardado. No se ha vuelto a apuntar.");
            }
        } else if (albaranes.confirmados(c.idProveedor(), c.fecha()).stream().anyMatch(compra::mismasLineasQue)) {
            throw new ReglaDeNegocioException("Ya hay una compra igual de este proveedor ese día. "
                    + "Si es otro ticket distinto, escribe su número y vuelve a guardar.");
        }
    }
}
