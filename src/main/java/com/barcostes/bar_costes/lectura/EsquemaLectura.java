package com.barcostes.bar_costes.lectura;

import java.util.List;
import java.util.Map;

/**
 * Esquema JSON (JSON Schema) de la salida estructurada (structured outputs).
 *
 * La API de Claude GARANTIZA que la respuesta cumple este esquema: tipos correctos,
 * todos los campos presentes y ninguno de más (additionalProperties: false). Así no
 * hay que "adivinar" cómo vendrá el texto ni limpiar respuestas mal formadas.
 *
 * Las "description" también son instrucciones para la IA: explican qué va en cada campo.
 */
final class EsquemaLectura {

    private EsquemaLectura() {
    }

    private static Map<String, Object> texto(String descripcion) {
        return Map.of("type", "string", "description", descripcion);
    }

    private static Map<String, Object> entero(String descripcion) {
        return Map.of("type", "integer", "description", descripcion);
    }

    private static Map<String, Object> numero(String descripcion) {
        return Map.of("type", "number", "description", descripcion);
    }

    static final Map<String, Object> LINEA = Map.of(
            "type", "object",
            "additionalProperties", false,
            "required", List.of("descripcion", "envase", "unidadesPorFormato", "contenidoPorUnidad",
                    "unidadMedida", "precioUnitarioSinIva", "ivaPorcentaje", "idArticuloCoincidente",
                    "idProductoCoincidente", "nombreProductoSugerido", "categoria", "dudas", "cantidad"),
            "properties", Map.ofEntries(
                    Map.entry("descripcion", texto("Descripción tal como aparece en el documento")),
                    Map.entry("envase", texto("Tipo de envase en español con mayúscula inicial: Botella, Garrafa, "
                            + "Lata, Caja, Bolsa, Tarro, Cubo, Bidón, Retráctil, Kilo (si se vende al peso)...")),
                    Map.entry("unidadesPorFormato", entero("Cuántas unidades trae UN formato (1 si es una sola)")),
                    Map.entry("contenidoPorUnidad", numero("Contenido de cada unidad en unidadMedida; 0 si no se sabe")),
                    Map.entry("unidadMedida", Map.of("type", "string",
                            "enum", List.of("KG", "G", "L", "ML", "UNID", "M", ""),
                            "description", "Unidad de contenidoPorUnidad; cadena vacía si no se sabe")),
                    Map.entry("precioUnitarioSinIva", numero("Precio SIN IVA de UN formato (o de 1 kg si se vende al "
                            + "peso), ya aplicado cualquier descuento de la línea")),
                    Map.entry("cantidad", numero("Cuántos formatos se han comprado (3 si son 3 cajas), o los kilos "
                            + "si se vende al peso (3.556); 0 si no se lee")),
                    Map.entry("ivaPorcentaje", numero("IVA de la línea: 4, 10 o 21")),
                    Map.entry("idArticuloCoincidente", entero("Id del formato del catálogo que es claramente el mismo "
                            + "producto Y el mismo formato; -1 si ninguno")),
                    Map.entry("idProductoCoincidente", entero("Id del producto del catálogo al que pertenece; -1 si ninguno")),
                    Map.entry("nombreProductoSugerido", texto("Nombre corto y genérico del producto en español "
                            + "(p. ej. «Ginebra Bombay Sapphire», «Queso cheddar»)")),
                    // El enum se genera desde CategoriaProducto: una sola fuente de verdad.
                    Map.entry("categoria", Map.of("type", "string",
                            "enum", java.util.Arrays.stream(com.barcostes.bar_costes.catalogo.CategoriaProducto.values())
                                    .map(Enum::name).toList(),
                            "description", "Familia del producto. LICORES incluye destilados, vermut y cremas; "
                                    + "DESPENSA: conservas, salsas, aceites; DESECHABLES: envases, guantes, limpieza")),
                    Map.entry("dudas", texto("Vacío si todo está claro; si algo no se lee bien o se ha deducido, "
                            + "explícalo en pocas palabras"))));

    static final Map<String, Object> LECTURA = Map.of(
            "type", "object",
            "additionalProperties", false,
            "required", List.of("proveedor", "idProveedorCoincidente", "fecha", "numeroDocumento", "lineas"),
            "properties", Map.of(
                    "proveedor", texto("Nombre comercial del proveedor que emite el documento (no el cliente)"),
                    "idProveedorCoincidente", entero("Id del proveedor del catálogo que es el mismo; -1 si ninguno"),
                    "fecha", texto("Fecha del documento en formato AAAA-MM-DD; cadena vacía si no aparece"),
                    "numeroDocumento", texto("Número de la factura, albarán o ticket tal como aparece; cadena vacía si no hay"),
                    "lineas", Map.of("type", "array", "items", LINEA)));
}
