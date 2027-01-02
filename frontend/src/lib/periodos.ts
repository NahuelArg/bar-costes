// Navegar por periodos (día, semana, mes, año). Funciones puras, con tests en periodos.test.ts.
//
// Las fechas son textos "AAAA-MM-DD" y se calculan en UTC: así el cambio de hora no
// convierte un día en el anterior (ver diasEntre en formato.ts).

import type { PeriodoCompras } from '../api/types'

export const PERIODOS: { valor: PeriodoCompras; texto: string }[] = [
  { valor: 'DIA', texto: 'Día' },
  { valor: 'SEMANA', texto: 'Semana' },
  { valor: 'MES', texto: 'Mes' },
  { valor: 'ANIO', texto: 'Año' },
]

const aISO = (d: Date) => d.toISOString().slice(0, 10)

function partes(iso: string): [number, number, number] {
  const [a, m, d] = iso.split('-').map(Number)
  return [a, m - 1, d]
}

/**
 * Una fecha del periodo anterior (pasos = -1) o siguiente (+1).
 * Mes y año van al día 1: el 31 de enero + 1 mes sería "31 de febrero", que JavaScript
 * convierte en marzo y se saltaría febrero.
 */
export function moverPeriodo(periodo: PeriodoCompras, fecha: string, pasos: number): string {
  const [a, m, d] = partes(fecha)
  switch (periodo) {
    case 'DIA':
      return aISO(new Date(Date.UTC(a, m, d + pasos)))
    case 'SEMANA':
      return aISO(new Date(Date.UTC(a, m, d + 7 * pasos)))
    case 'MES':
      return aISO(new Date(Date.UTC(a, m + pasos, 1)))
    case 'ANIO':
      return aISO(new Date(Date.UTC(a + pasos, 0, 1)))
  }
}

const formato = (opciones: Intl.DateTimeFormatOptions, iso: string) =>
  new Intl.DateTimeFormat('es-ES', { ...opciones, timeZone: 'UTC' }).format(new Date(Date.UTC(...partes(iso))))

/** "sábado, 2 de enero de 2027", "28 dic – 3 ene 2027", "enero de 2027", "2027". */
export function tituloPeriodo(periodo: PeriodoCompras, fecha: string): string {
  switch (periodo) {
    case 'DIA':
      return formato({ weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' }, fecha)
    case 'SEMANA': {
      const [a, m, d] = partes(fecha)
      const desdeLunes = (new Date(Date.UTC(a, m, d)).getUTCDay() + 6) % 7 // getUTCDay(): domingo = 0
      const lunes = moverPeriodo('DIA', fecha, -desdeLunes)
      const domingo = moverPeriodo('DIA', lunes, 6)
      const corta = (iso: string) => formato({ day: 'numeric', month: 'short' }, iso)
      return `${corta(lunes)} – ${corta(domingo)} ${domingo.slice(0, 4)}`
    }
    case 'MES':
      return formato({ month: 'long', year: 'numeric' }, fecha)
    case 'ANIO':
      return fecha.slice(0, 4)
  }
}
