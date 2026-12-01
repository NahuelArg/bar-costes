package com.barcostes.bar_costes.catalogo;

/**
 * Familias de producto de un bar, para agrupar las listas (como hace Makro en sus
 * albaranes: "Bebidas blancas", "Licores", "Salsas frías"...).
 *
 * Lista FIJA a propósito: nadie tiene que mantenerla y la IA puede asignarla sola al
 * leer un ticket. El texto que ve el usuario (con icono) vive en el frontend
 * (lib/textos.ts); aquí solo el código estable que se guarda en la base de datos.
 *
 * IMPORTANTE: debe coincidir con el CHECK de producto.categoria en V5__categoria_producto.sql.
 */
public enum CategoriaProducto {
    CERVEZAS,
    VINOS,
    LICORES,          // licores y destilados: ginebra, ron, whisky, vermut, cremas...
    REFRESCOS,        // refrescos, zumos y aguas
    CAFES,            // café, infusiones, leche para el café, azúcar
    LACTEOS,          // lácteos y quesos
    CARNES,           // carnes y embutidos
    PESCADOS,         // pescados, mariscos y conservas de pescado
    FRUTAS_VERDURAS,
    PANADERIA,        // pan y bollería
    DESPENSA,         // conservas, salsas, aceites, harinas, especias
    PREPARADOS,       // pintxos, platos y bases ya elaborados
    DESECHABLES,      // envases, servilletas, guantes, limpieza
    OTROS
}
