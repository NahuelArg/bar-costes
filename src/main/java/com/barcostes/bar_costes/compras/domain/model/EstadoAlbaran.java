package com.barcostes.bar_costes.compras.domain.model;

/** Ciclo de vida de un albarán. Ver V8__compras_albaranes.sql. */
public enum EstadoAlbaran {
    /** Leído por la IA, pendiente de revisar. No cuenta para costes ni inventario. */
    BORRADOR_IA,
    /** Revisado por una persona. Inmutable: es lo que se compró de verdad. */
    CONFIRMADO,
    /** Borrador descartado (foto equivocada, duplicado...). Se guarda para auditoría. */
    ANULADO
}
