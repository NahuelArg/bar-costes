/**
 * Reduce una foto del móvil antes de subirla.
 *
 * Una foto de móvil pesa 3-8 MB y mide 4000 px: más de lo que hace falta para leer un
 * ticket, más lenta de subir con mala cobertura y más cara de procesar por la IA.
 * La redibujamos en un <canvas> a 2000 px como máximo y la guardamos como JPEG al 85 %.
 * Resultado típico: 300-600 KB y el texto sigue perfectamente legible.
 *
 * Los PDF se envían tal cual (ya son texto/vectores).
 */
export async function prepararArchivo(archivo: File): Promise<{ archivo: Blob; nombre: string }> {
  if (archivo.type === 'application/pdf' || !archivo.type.startsWith('image/')) {
    return { archivo, nombre: archivo.name }
  }
  const LADO_MAX = 2000
  // createImageBitmap decodifica la imagen respetando la orientación EXIF (foto girada).
  const imagen = await createImageBitmap(archivo, { imageOrientation: 'from-image' })
  const escala = Math.min(1, LADO_MAX / Math.max(imagen.width, imagen.height))
  const canvas = document.createElement('canvas')
  canvas.width = Math.round(imagen.width * escala)
  canvas.height = Math.round(imagen.height * escala)
  canvas.getContext('2d')!.drawImage(imagen, 0, 0, canvas.width, canvas.height)
  imagen.close()
  const blob = await new Promise<Blob>((ok, error) =>
    canvas.toBlob((b) => (b ? ok(b) : error(new Error('No se ha podido procesar la foto'))), 'image/jpeg', 0.85),
  )
  return { archivo: blob, nombre: archivo.name.replace(/\.\w+$/, '') + '.jpg' }
}
