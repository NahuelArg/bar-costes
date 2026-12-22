package com.barcostes.bar_costes.compras.infrastructure.web;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonRawValue;

import com.barcostes.bar_costes.compras.domain.model.Albaran;
import com.barcostes.bar_costes.compras.domain.model.EstadoAlbaran;
import com.barcostes.bar_costes.compras.domain.model.LineaAlbaran;

/**
 * Respuesta de /api/albaranes. version hay que devolverla en el PUT (bloqueo optimista).
 * descuadre = total del documento - suma de líneas (null si no hay total): aviso, no error.
 */
public record AlbaranResponse(
        Integer id,
        EstadoAlbaran estado,
        int version,
        Integer idProveedor,
        String numeroDocumento,
        LocalDate fecha,
        BigDecimal totalDocumento,
        BigDecimal sumaLineas,
        BigDecimal descuadre,
        Instant confirmadoEn,
        List<Linea> lineas,
        Integer preciosActualizados) {   // solo al confirmar

    public record Linea(int numeroLinea, String descripcionOriginal, Integer idArticulo, BigDecimal cantidad,
                        BigDecimal importe, BigDecimal importePorFormato,
                        // JSON tal cual: la propuesta de la IA para dar de alta el formato
                        @JsonRawValue String propuestaIa) {

        static Linea from(LineaAlbaran l) {
            return new Linea(l.numeroLinea(), l.descripcionOriginal(), l.idArticulo(), l.cantidad(), l.importe(),
                    l.importePorFormato(), l.propuestaIa());
        }
    }

    static AlbaranResponse from(Albaran a) {
        return from(a, null);
    }

    static AlbaranResponse from(Albaran a, Integer preciosActualizados) {
        var c = a.getCabecera();
        return new AlbaranResponse(a.getId().orElse(null), a.getEstado(), a.getVersion(), c.idProveedor(),
                c.numeroDocumento(), c.fecha(), c.totalDocumento(), a.sumaLineas(), a.descuadre().orElse(null),
                a.getConfirmadoEn().orElse(null), a.getLineas().stream().map(Linea::from).toList(),
                preciosActualizados);
    }
}
