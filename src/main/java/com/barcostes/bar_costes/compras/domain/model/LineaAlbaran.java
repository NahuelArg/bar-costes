package com.barcostes.bar_costes.compras.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.Optional;

/**
 * Una línea del albarán: "3 cajas de Mahou 24x33cl por 54,00 EUR".
 *
 * Es un record (inmutable): para corregir una línea se sustituye por otra nueva.
 * El constructor compacto valida lo que debe cumplirse SIEMPRE, también en borrador.
 *
 * @param numeroLinea         posición en el documento (1, 2, 3...)
 * @param descripcionOriginal texto tal cual del ticket, para comparar con lo que entendió la IA
 * @param idArticulo          formato de compra del catálogo; null si la IA no lo reconoció (solo en borrador)
 * @param cantidad            número de formatos comprados (3 cajas)
 * @param importe             total de la línea, IVA incluido (54,00)
 * @param propuestaIa         lo que propuso la IA para una línea sin formato (JSON tal cual), o null.
 *                            El dominio no lo interpreta: solo lo guarda para enseñarlo en la revisión.
 */
public record LineaAlbaran(int numeroLinea, String descripcionOriginal, Integer idArticulo,
                           BigDecimal cantidad, BigDecimal importe, String propuestaIa) {

    private static final int ESCALA = 4;

    public LineaAlbaran {
        if (numeroLinea <= 0) {
            throw new IllegalArgumentException("numeroLinea debe ser mayor que 0");
        }
        if (descripcionOriginal == null || descripcionOriginal.isBlank()) {
            throw new IllegalArgumentException("descripcionOriginal es obligatoria");
        }
        Objects.requireNonNull(cantidad, "cantidad");
        Objects.requireNonNull(importe, "importe");
        if (cantidad.signum() <= 0) {
            throw new IllegalArgumentException("cantidad debe ser mayor que 0");
        }
        if (importe.signum() < 0) {
            throw new IllegalArgumentException("importe no puede ser negativo");
        }
        descripcionOriginal = descripcionOriginal.trim();
    }

    /** Línea escrita o corregida a mano: sin propuesta de la IA. */
    public LineaAlbaran(int numeroLinea, String descripcionOriginal, Integer idArticulo,
                        BigDecimal cantidad, BigDecimal importe) {
        this(numeroLinea, descripcionOriginal, idArticulo, cantidad, importe, null);
    }

    /** La misma línea con la propuesta de la IA que tenía antes (al corregir no se pierde). */
    public LineaAlbaran conPropuesta(String propuesta) {
        return new LineaAlbaran(numeroLinea, descripcionOriginal, idArticulo, cantidad, importe, propuesta);
    }

    public Optional<Integer> articulo() {
        return Optional.ofNullable(idArticulo);
    }

    /**
     * Lo pagado por UN formato: 3 cajas por 100,00 EUR -> 33,3333 EUR por caja.
     * Es el importe que acabará en la tabla precio al confirmar.
     */
    public BigDecimal importePorFormato() {
        return importe.divide(cantidad, ESCALA, RoundingMode.HALF_UP);
    }
}
