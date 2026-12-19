import { describe, expect, it } from 'vitest'
import { agruparPorCategoria, cantidadConUnidad, formatearFecha, porUnidad, tituloPorUnidad } from './textos'

describe('textos en español', () => {
  it('cantidades con unidad legible', () => {
    expect(cantidadConUnidad(330, 'ML')).toBe('330 ml')
    expect(cantidadConUnidad(0.5, 'KG')).toBe('0,5 kg')
    expect(cantidadConUnidad(50, 'L')).toBe('50 L')
    expect(cantidadConUnidad(1, 'UNID')).toBe('1 unidad')
    expect(cantidadConUnidad(24, 'UNID')).toBe('24 unidades')
    expect(cantidadConUnidad(106, 'M')).toBe('106 m')
  })

  it('precio por unidad base', () => {
    expect(porUnidad('L')).toBe('el litro')
    expect(porUnidad('KG')).toBe('el kilo')
    expect(porUnidad('UNID')).toBe('la unidad')
    expect(porUnidad('M')).toBe('el metro')
    expect(tituloPorUnidad('KG')).toBe('Por kilo')
  })

  it('fechas sin moverse de día', () => {
    expect(formatearFecha('2026-11-25')).toMatch(/^25 nov 2026$/)
    expect(formatearFecha('2026-01-01')).toMatch(/^1 ene 2026$/)
  })
})

describe('agruparPorCategoria', () => {
  it('ordena por categoría, sin grupos vacíos y respetando el orden de cada grupo', () => {
    const items = [
      { n: 'Ginebra', c: 'LICORES' as const },
      { n: 'Mahou', c: 'CERVEZAS' as const },
      { n: 'Ron', c: 'LICORES' as const },
    ]
    const grupos = agruparPorCategoria(items, (i) => i.c)
    expect(grupos.map((g) => g.valor)).toEqual(['CERVEZAS', 'LICORES'])
    expect(grupos[1].items.map((i) => i.n)).toEqual(['Ginebra', 'Ron'])
  })
})
