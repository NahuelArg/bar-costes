package com.barcostes.bar_costes.compras.infrastructure.web;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.barcostes.bar_costes.compras.application.EstadisticasComprasService;
import com.barcostes.bar_costes.compras.domain.model.EstadisticasCompras.PorProducto;
import com.barcostes.bar_costes.compras.domain.model.PeriodoCompras;

/**
 *   GET /api/compras/estadisticas?periodo=DIA|SEMANA|MES|ANIO&fecha=AAAA-MM-DD
 *
 * fecha es cualquier día del periodo (si no llega, hoy). Solo cuentan los albaranes confirmados,
 * por la fecha del documento y no por la de subida. Importes con IVA.
 */
@RestController
public class EstadisticasComprasController {

    private final EstadisticasComprasService service;

    public EstadisticasComprasController(EstadisticasComprasService service) {
        this.service = service;
    }

    public record EstadisticasComprasResponse(PeriodoCompras periodo, LocalDate desde, LocalDate hasta,
                                              BigDecimal gastado, int numeroCompras, List<PorProducto> productos) {
    }

    @GetMapping("/api/compras/estadisticas")
    public EstadisticasComprasResponse estadisticas(
            @RequestParam PeriodoCompras periodo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        var r = service.calcular(periodo, fecha);
        var e = r.estadisticas();
        return new EstadisticasComprasResponse(periodo, r.rango().desde(), r.rango().hasta(),
                e.gastado(), e.numeroCompras(), e.productos());
    }
}
