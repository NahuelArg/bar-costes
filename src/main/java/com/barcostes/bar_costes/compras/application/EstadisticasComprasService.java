package com.barcostes.bar_costes.compras.application;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.barcostes.bar_costes.compras.domain.model.EstadisticasCompras;
import com.barcostes.bar_costes.compras.domain.model.PeriodoCompras;
import com.barcostes.bar_costes.compras.domain.model.PeriodoCompras.Rango;
import com.barcostes.bar_costes.compras.domain.port.ConsultaComprasPort;

/** Caso de uso: estadísticas de compras del día, semana, mes o año que contiene una fecha. */
@Service
public class EstadisticasComprasService {

    private final ConsultaComprasPort compras;
    private final Clock clock;

    public EstadisticasComprasService(ConsultaComprasPort compras, Clock clock) {
        this.compras = compras;
        this.clock = clock;
    }

    public record Resultado(Rango rango, EstadisticasCompras estadisticas) {
    }

    /** @param fecha cualquier día del periodo; null = hoy (en la zona horaria del bar) */
    @Transactional(readOnly = true)
    public Resultado calcular(PeriodoCompras periodo, LocalDate fecha) {
        Rango rango = periodo.que(fecha == null ? LocalDate.now(clock) : fecha);
        return new Resultado(rango, EstadisticasCompras.de(compras.lineasCompradas(rango.desde(), rango.hasta())));
    }
}
