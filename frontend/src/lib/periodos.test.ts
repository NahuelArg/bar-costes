import { describe, expect, it } from 'vitest'
import type { PeriodoCompras } from '../api/types'
import { moverPeriodo, tituloPeriodo } from './periodos'

describe('moverPeriodo', () => {
  it.each<[PeriodoCompras, string, number, string]>([
    ['DIA', '2027-01-01', -1, '2026-12-31'],
    ['DIA', '2027-03-28', 1, '2027-03-29'], // cambio de hora en España
    ['SEMANA', '2027-01-02', -1, '2026-12-26'],
    ['MES', '2027-01-31', 1, '2027-02-01'], // no se salta febrero
    ['MES', '2027-01-15', -1, '2026-12-01'],
    ['ANIO', '2028-02-29', 1, '2029-01-01'],
  ])('%s %s %i -> %s', (periodo, fecha, pasos, esperado) => {
    expect(moverPeriodo(periodo, fecha, pasos)).toBe(esperado)
  })
})

describe('tituloPeriodo', () => {
  it.each<[PeriodoCompras, string, string]>([
    ['DIA', '2027-01-02', 'sábado, 2 de enero de 2027'],
    ['SEMANA', '2027-01-02', '28 dic – 3 ene 2027'],
    ['SEMANA', '2027-01-03', '28 dic – 3 ene 2027'], // el domingo cierra la semana
    ['SEMANA', '2027-01-04', '4 ene – 10 ene 2027'],
    ['MES', '2027-01-02', 'enero de 2027'],
    ['ANIO', '2027-01-02', '2027'],
  ])('%s %s -> %s', (periodo, fecha, esperado) => {
    expect(tituloPeriodo(periodo, fecha)).toBe(esperado)
  })
})
