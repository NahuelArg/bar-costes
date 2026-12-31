package com.barcostes.bar_costes.compras.domain.port;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Puerto hacia la IA que lee la foto o el PDF del albarán. Hoy lo implementa un adaptador
 * sobre el módulo lectura; la tarea #8 moverá el lector de Claude aquí sin cambiar este contrato.
 */
public interface ExtractorReciboPort {

    ReciboExtraido extraer(byte[] contenido, String tipoMime);

    /**
     * Lo leído, ya validado contra el catálogo (ids inventados descartados).
     *
     * @param extraccionJson lectura completa en JSON, para auditoría (albaran.extraccion_ia)
     */
    record ReciboExtraido(Integer idProveedor, LocalDate fecha, List<LineaExtraida> lineas, String extraccionJson) {
        public ReciboExtraido {
            lineas = List.copyOf(lineas);
        }
    }

    /**
     * @param importe        total de la línea con IVA
     * @param propuestaJson  formato o producto nuevo que propone la IA si no reconoce el formato, o null
     */
    record LineaExtraida(String descripcion, Integer idArticulo, BigDecimal cantidad, BigDecimal importe,
                         String propuestaJson) {
    }
}
