package com.barcostes.bar_costes.compras.domain.model;

import java.util.List;

import com.barcostes.bar_costes.shared.domain.ReglaDeNegocioException;

/** Se intenta confirmar un borrador al que le faltan datos. Lleva la lista completa de problemas. */
public class AlbaranIncompletoException extends ReglaDeNegocioException {

    private final List<String> problemas;

    public AlbaranIncompletoException(List<String> problemas) {
        super("El albarán no se puede confirmar: " + String.join("; ", problemas));
        this.problemas = List.copyOf(problemas);
    }

    public List<String> getProblemas() {
        return problemas;
    }
}
