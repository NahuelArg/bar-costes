package com.barcostes.bar_costes.compras.domain.port;

import java.time.LocalDate;
import java.util.List;

import com.barcostes.bar_costes.compras.domain.model.LineaComprada;

/** Lectura de lo comprado. Separado de AlbaranRepositoryPort: consultar no necesita el agregado entero. */
public interface ConsultaComprasPort {

    /** Líneas de albaranes CONFIRMADOS con fecha entre desde y hasta, ambas incluidas. */
    List<LineaComprada> lineasCompradas(LocalDate desde, LocalDate hasta);
}
