package com.barcostes.bar_costes.catalogo;

import java.math.BigDecimal;

/**
 * Unidad en la que se mide el contenido de un articulo.
 *
 * Usamos un enum (enumeración) en lugar de un String libre para que el compilador
 * y Jackson solo acepten estos valores: si el cliente envía "LITROS", la petición
 * se rechaza con 400 antes de llegar a la base de datos.
 *
 * IMPORTANTE: debe coincidir con el CHECK de articulo.unidad_medida en V1__crear_catalogo.sql.
 * Si añades un valor aquí, necesitas una migración nueva (V3...) que amplíe ese CHECK.
 *
 * Además de la lista de valores, el enum contiene comportamiento: cada unidad sabe
 * cuál es su unidad base y cómo convertirse a ella. Poner esta lógica aquí (y no en
 * un if/else repartido por el código) es aplicar "Tell, don't ask": el conocimiento
 * sobre las unidades vive en un único sitio.
 */
public enum UnidadMedida {
    KG,   // kilogramos
    G,    // gramos
    ML,   // mililitros
    L,    // litros
    UNID, // unidades sueltas (p. ej. huevos, limones)
    M;    // metros (bobinas de papel, papel higiénico, film...): ver V8

    // Constante para no crear el mismo BigDecimal cada vez. Se crea desde un String
    // ("0.001") y no desde un double (0.001): new BigDecimal(0.001) arrastraría el
    // error de representación binaria del double (0.001000000000000000020816...).
    private static final BigDecimal MIL_AVOS = new BigDecimal("0.001");

    /**
     * Unidad en la que se comparan los costes: KG y G -> KG; L y ML -> L; UNID -> UNID; M -> M.
     *
     * "switch expression" (Java 14+): si mañana se añade una constante nueva al enum
     * y no se contempla aquí, el código NO compila. El compilador nos avisa del olvido.
     */
    public UnidadMedida unidadBase() {
        return switch (this) {
            case KG, G -> KG;
            case L, ML -> L;
            case UNID -> UNID;
            case M -> M;
        };
    }

    /**
     * Por cuánto hay que multiplicar una cantidad en esta unidad para pasarla a la base.
     * Ejemplo: 500 G * 0.001 = 0.5 KG; 330 ML * 0.001 = 0.33 L; 2 KG * 1 = 2 KG.
     */
    public BigDecimal factorABase() {
        return switch (this) {
            case G, ML -> MIL_AVOS;
            case KG, L, UNID, M -> BigDecimal.ONE;
        };
    }
}
