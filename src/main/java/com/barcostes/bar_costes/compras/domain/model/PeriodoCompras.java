package com.barcostes.bar_costes.compras.domain.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/** Periodo por el que se agrupan las compras. Cada uno sabe qué días abarca. */
public enum PeriodoCompras {
    DIA, SEMANA, MES, ANIO;

    /** Primer y último día, AMBOS incluidos. */
    public record Rango(LocalDate desde, LocalDate hasta) {
    }

    /** El día, la semana (de lunes a domingo), el mes o el año que contiene la fecha. */
    public Rango que(LocalDate fecha) {
        return switch (this) {
            case DIA -> new Rango(fecha, fecha);
            case SEMANA -> {
                LocalDate lunes = fecha.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                yield new Rango(lunes, lunes.plusDays(6));
            }
            case MES -> new Rango(fecha.withDayOfMonth(1), fecha.with(TemporalAdjusters.lastDayOfMonth()));
            case ANIO -> new Rango(fecha.withDayOfYear(1), fecha.with(TemporalAdjusters.lastDayOfYear()));
        };
    }
}
