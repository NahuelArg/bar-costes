package com.barcostes.bar_costes.catalogo;

/**
 * Unidad en la que se mide el contenido de un articulo.
 *
 * Usamos un enum (enumeración) en lugar de un String libre para que el compilador
 * y Jackson solo acepten estos valores: si el cliente envía "LITROS", la petición
 * se rechaza con 400 antes de llegar a la base de datos.
 *
 * IMPORTANTE: debe coincidir con el CHECK de articulo.unidad_medida en V1__crear_catalogo.sql.
 * Si añades un valor aquí, necesitas una migración nueva (V3...) que amplíe ese CHECK.
 */
public enum UnidadMedida {
    KG,   // kilogramos
    G,    // gramos
    ML,   // mililitros
    L,    // litros
    UNID  // unidades sueltas (p. ej. huevos, limones)
}
