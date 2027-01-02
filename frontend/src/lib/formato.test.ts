// Tests unitarios con Vitest (equivalente a JUnit en el mundo JavaScript).
// describe = agrupa (como @Nested), it = un caso (como @Test), expect = aserción.
import { describe, expect, it } from 'vitest'
import {
  coincide, cuentaPorUnidad, describirFormato, diasEntre, formatearEuros, hoyISO, parsearDecimal, parsearImporte,
  textoAntiguedad,
} from './formato'

describe('parsearImporte', () => {
  it.each([
    ['18,50', 18.5],
    ['18.50', 18.5],
    ['24', 24],
    ['0', 0],
    [' 3,5 ', 3.5],
  ])('acepta "%s"', (texto, esperado) => {
    expect(parsearImporte(texto)).toBe(esperado)
  })

  it.each(['', 'abc', '-1', '1,234', '1.2.3', '18,'])('rechaza "%s"', (texto) => {
    expect(parsearImporte(texto)).toBeNull()
  })
})

describe('cuentaPorUnidad', () => {
  it('enseña la división completa: kilo entre unidades', () => {
    // Intl separa el número y el € con un espacio duro (U+00A0): se normaliza para comparar.
    expect(cuentaPorUnidad(8, 25)?.replaceAll('\u00a0', ' ')).toBe('8,00 € ÷ 25 = 0,32 € cada una')
  })

  it('no divide entre cero', () => {
    expect(cuentaPorUnidad(8, 0)).toBeNull()
  })
})

describe('hoyISO', () => {
  it('usa la fecha local y rellena con ceros', () => {
    // new Date(año, mes0, día, hora) se interpreta en hora LOCAL.
    expect(hoyISO(new Date(2026, 0, 5, 0, 30))).toBe('2026-01-05')
  })
})

describe('diasEntre', () => {
  it('cuenta días completos', () => {
    expect(diasEntre('2026-11-01', '2026-12-01')).toBe(30)
    expect(diasEntre('2026-12-01', '2026-12-01')).toBe(0)
  })

  it('no se descuadra con el cambio de hora de octubre', () => {
    expect(diasEntre('2026-10-24', '2026-10-26')).toBe(2)
  })
})

describe('textos', () => {
  it('antigüedad legible', () => {
    expect(textoAntiguedad(0)).toBe('hoy')
    expect(textoAntiguedad(1)).toBe('ayer')
    expect(textoAntiguedad(45)).toBe('hace 45 días')
  })

  it('formatea euros en español', () => {
    // Intl usa un espacio duro (U+00A0) antes del €; lo normalizamos para comparar.
    expect(formatearEuros(2.34).replace(/\s/g, ' ')).toBe('2,34 €')
  })

  it('describe el formato del envase', () => {
    const base = { formato: 'Caja', contenidoPorUnidad: 330, unidadMedida: 'ML' as const }
    expect(describirFormato({ ...base, unidadesPorFormato: 24 })).toBe('Caja 24 × 330 ml')
    expect(describirFormato({ ...base, unidadesPorFormato: 1 })).toBe('Caja 330 ml')
  })

  it('busca sin tildes ni mayúsculas', () => {
    expect(coincide('Azúcar blanco', 'azucar')).toBe(true)
    expect(coincide('Cerveza', 'vino')).toBe(false)
  })
})

describe('parsearDecimal', () => {
  it('respeta el máximo de decimales', () => {
    expect(parsearDecimal('0,333', 3)).toBe(0.333)
    expect(parsearDecimal('0,3333', 3)).toBeNull()
  })
})

describe('parsearDecimal con 0 decimales', () => {
  it('solo acepta enteros', () => {
    expect(parsearDecimal('24', 0)).toBe(24)
    expect(parsearDecimal('2,5', 0)).toBeNull()
  })
})

describe('describirFormato en palabras', () => {
  it('productos al peso y paquetes de unidades', () => {
    expect(describirFormato({ formato: 'Kilo', unidadesPorFormato: 1, contenidoPorUnidad: 1, unidadMedida: 'KG' }))
      .toBe('Al peso (por kilo)')
    expect(describirFormato({ formato: 'Retráctil', unidadesPorFormato: 25, contenidoPorUnidad: 1, unidadMedida: 'UNID' }))
      .toBe('Retráctil 25 unidades')
    expect(describirFormato({ formato: 'Botellín', unidadesPorFormato: 1, contenidoPorUnidad: 1, unidadMedida: 'UNID' }))
      .toBe('Botellín 1 unidad')
  })
})
