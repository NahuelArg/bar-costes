package com.barcostes.bar_costes.lectura;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.barcostes.bar_costes.catalogo.Articulo;
import com.barcostes.bar_costes.catalogo.ArticuloRepository;
import com.barcostes.bar_costes.catalogo.PrecioRepository;
import com.barcostes.bar_costes.catalogo.Producto;
import com.barcostes.bar_costes.catalogo.ProductoRepository;
import com.barcostes.bar_costes.catalogo.Proveedor;
import com.barcostes.bar_costes.catalogo.ProveedorRepository;
import com.barcostes.bar_costes.catalogo.TipoIva;
import com.barcostes.bar_costes.catalogo.TipoIvaRepository;
import com.barcostes.bar_costes.catalogo.UnidadMedida;
import com.barcostes.bar_costes.comun.ReferenciaInvalidaException;
import com.barcostes.bar_costes.lectura.ConfirmarLecturaRequest.LineaConfirmada;
import com.barcostes.bar_costes.lectura.ConfirmarLecturaRequest.NuevoFormato;
import com.barcostes.bar_costes.lectura.LecturaResponse.LineaLeida;

/**
 * Lectura de tickets/facturas en dos pasos (patrón "revisión humana", human-in-the-loop):
 *
 *  1. leer():      archivo -> IA -> datos VALIDADOS para revisar. No guarda nada.
 *  2. confirmar(): lo revisado por la persona -> se guarda todo en una transacción.
 *
 * La IA puede equivocarse (foto borrosa, descripción ambigua), así que nunca se guarda
 * nada sin que alguien lo confirme, y todo lo que devuelve se comprueba aquí.
 */
@Service
public class LecturaService {

    /** Tipos admitidos y tamaño máximo (la API admite imágenes de hasta ~5 MB). */
    private static final Set<String> TIPOS_IMAGEN = Set.of("image/jpeg", "image/png", "image/webp");
    private static final long MAX_IMAGEN = 5L * 1024 * 1024;
    private static final long MAX_PDF = 20L * 1024 * 1024;

    private final LectorDocumentos lector;
    private final ProveedorRepository proveedorRepository;
    private final ProductoRepository productoRepository;
    private final ArticuloRepository articuloRepository;
    private final PrecioRepository precioRepository;
    private final TipoIvaRepository tipoIvaRepository;
    private final RegistroCompras compras;

    public LecturaService(LectorDocumentos lector, ProveedorRepository proveedorRepository,
                          ProductoRepository productoRepository, ArticuloRepository articuloRepository,
                          PrecioRepository precioRepository, TipoIvaRepository tipoIvaRepository,
                          RegistroCompras compras) {
        this.lector = lector;
        this.proveedorRepository = proveedorRepository;
        this.productoRepository = productoRepository;
        this.articuloRepository = articuloRepository;
        this.precioRepository = precioRepository;
        this.tipoIvaRepository = tipoIvaRepository;
        this.compras = compras;
    }

    // =====================================================================
    // 1) LEER
    // =====================================================================

    /*
     * Sin @Transactional a propósito: la llamada a la IA tarda varios segundos y no
     * queremos tener una conexión a la base de datos ocupada mientras tanto. Cada
     * consulta al repositorio abre y cierra su propia transacción corta.
     */
    public LecturaResponse leer(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw new ArchivoNoValidoException("No se ha recibido ningún archivo.");
        }
        try {
            return leer(archivo.getBytes(), archivo.getContentType());
        } catch (IOException e) {
            throw new ArchivoNoValidoException("No se ha podido leer el archivo subido.");
        }
    }

    /** Lo mismo con los bytes ya en memoria (lo usa compras a través de su puerto ExtractorReciboPort). */
    public LecturaResponse leer(byte[] contenido, String tipoMime) {
        String tipo = validarArchivo(contenido, tipoMime);

        // Catálogo actual: la IA lo usa para reconocer lo que ya tenemos.
        Map<Integer, Proveedor> proveedores = porId(proveedorRepository.findAll(), Proveedor::getId);
        Map<Integer, Producto> productos = porId(productoRepository.findAll(), Producto::getId);
        Map<Integer, Articulo> articulos = porId(articuloRepository.findAll(), Articulo::getId);
        List<TipoIva> tiposIva = tipoIvaRepository.findAll();

        LecturaIa ia = lector.leer(contenido, tipo, describirCatalogo(proveedores, productos, articulos));

        List<LineaLeida> lineas = (ia.lineas() == null ? List.<LecturaIa.LineaIa>of() : ia.lineas()).stream()
                .map(l -> validarLinea(l, productos, articulos, tiposIva))
                .toList();
        return new LecturaResponse(
                vacioANull(ia.proveedor()),
                proveedorReconocido(ia, proveedores),
                fecha(ia.fecha()),
                recortar(vacioANull(ia.numeroDocumento()), 50),
                lineas);
    }

    /**
     * Proveedor ya existente para lo leído:
     *  1. El id que propone la IA, si existe (un id inventado se descarta).
     *  2. Si no, uno cuyo nombre coincida exactamente (sin mayúsculas ni espacios extra).
     *     La IA es prudente y ante dos "Makro" duplicados responde "ninguno"; esta regla
     *     determinista lo resuelve eligiendo el de id más bajo (el más antiguo).
     */
    static Integer proveedorReconocido(LecturaIa ia, Map<Integer, Proveedor> proveedores) {
        if (proveedores.containsKey(ia.idProveedorCoincidente())) {
            return ia.idProveedorCoincidente();
        }
        String leido = ia.proveedor() == null ? "" : ia.proveedor().trim();
        return proveedores.values().stream()          // TreeMap: ya ordenado por id
                .filter(p -> !leido.isEmpty() && p.getNombre().trim().equalsIgnoreCase(leido))
                .map(Proveedor::getId)
                .findFirst()
                .orElse(null);
    }

    private static String validarArchivo(byte[] contenido, String tipoMime) {
        if (contenido == null || contenido.length == 0) {
            throw new ArchivoNoValidoException("No se ha recibido ningún archivo.");
        }
        String tipo = tipoMime == null ? "" : tipoMime.toLowerCase();
        if (TIPOS_IMAGEN.contains(tipo)) {
            if (contenido.length > MAX_IMAGEN) {
                throw new ArchivoNoValidoException("La foto supera los 5 MB. Prueba con una foto más pequeña.");
            }
            return tipo;
        }
        if ("application/pdf".equals(tipo)) {
            if (contenido.length > MAX_PDF) {
                throw new ArchivoNoValidoException("El PDF supera los 20 MB.");
            }
            return tipo;
        }
        throw new ArchivoNoValidoException("Formato no admitido. Sube una foto (JPG, PNG, WEBP) o un PDF.");
    }

    /**
     * Texto con el catálogo que se envía a la IA. Ejemplo:
     *   PROVEEDORES
     *   - 1: Makro
     *   FORMATOS
     *   - 17: Cerveza · Caja 24 x 330 ML
     */
    static String describirCatalogo(Map<Integer, Proveedor> proveedores, Map<Integer, Producto> productos,
                                    Map<Integer, Articulo> articulos) {
        StringBuilder sb = new StringBuilder("PROVEEDORES\n");
        proveedores.values().forEach(p -> sb.append("- ").append(p.getId()).append(": ").append(p.getNombre()).append('\n'));
        sb.append("PRODUCTOS\n");
        productos.values().forEach(p -> sb.append("- ").append(p.getId()).append(": ").append(p.getNombre()).append('\n'));
        sb.append("FORMATOS (id: producto · envase unidades x contenido unidad)\n");
        articulos.values().forEach(a -> sb.append("- ").append(a.getId()).append(": ")
                .append(a.getProducto().getNombre()).append(" · ").append(a.getFormato()).append(' ')
                .append(a.getUnidadesPorFormato()).append(" x ")
                .append(a.getContenidoPorUnidad().stripTrailingZeros().toPlainString()).append(' ')
                .append(a.getUnidadMedida()).append('\n'));
        return sb.toString();
    }

    /** Valida y normaliza lo que devuelve la IA para una línea. */
    private static LineaLeida validarLinea(LecturaIa.LineaIa l, Map<Integer, Producto> productos,
                                           Map<Integer, Articulo> articulos, List<TipoIva> tiposIva) {
        Articulo articulo = articulos.get(l.idArticuloCoincidente());
        Integer idProducto = articulo != null ? articulo.getProducto().getId()
                : productos.containsKey(l.idProductoCoincidente()) ? l.idProductoCoincidente() : null;

        BigDecimal precio = noNegativo(l.precioUnitarioSinIva());
        BigDecimal iva = noNegativo(l.ivaPorcentaje());
        TipoIva tipoIva = tiposIva.stream()
                .filter(t -> t.getPorcentaje().compareTo(iva) == 0)
                .findFirst().orElse(null);
        // Importe CON IVA (lo que se guarda en la app), calculado aquí y no por la IA:
        // la aritmética la hace Java, que no se equivoca con los decimales.
        BigDecimal conIva = precio.multiply(BigDecimal.ONE.add(iva.divide(BigDecimal.valueOf(100))))
                .setScale(2, RoundingMode.HALF_UP);

        return new LineaLeida(
                l.descripcion(),
                articulo != null ? articulo.getId() : null,
                idProducto,
                vacioANull(l.nombreProductoSugerido()),
                categoria(l.categoria()),
                vacioANull(l.envase()),
                Math.max(1, l.unidadesPorFormato()),
                l.contenidoPorUnidad() > 0 ? BigDecimal.valueOf(l.contenidoPorUnidad()) : null,
                unidad(l.unidadMedida()),
                precio,
                iva,
                tipoIva != null ? tipoIva.getId() : null,
                conIva,
                vacioANull(l.dudas()),
                cantidad(l.cantidad()));
    }

    // =====================================================================
    // 2) CONFIRMAR
    // =====================================================================

    /**
     * Guarda lo revisado. @Transactional: todo o nada. Si la línea 7 falla, tampoco
     * se guardan las 6 anteriores, y el usuario puede corregir y volver a enviar.
     */
    @Transactional
    public ConfirmarLecturaResponse confirmar(ConfirmarLecturaRequest r) {
        Contador c = new Contador();
        Proveedor proveedor = resolverProveedor(r.proveedor(), c);

        List<RegistroCompras.Linea> compradas = new ArrayList<>();
        Set<Integer> idsArticulo = new LinkedHashSet<>();
        for (int i = 0; i < r.lineas().size(); i++) {
            LineaConfirmada linea = r.lineas().get(i);
            Articulo articulo = resolverArticulo(linea, "lineas[" + i + "]", c);
            idsArticulo.add(articulo.getId());
            compradas.add(new RegistroCompras.Linea(
                    linea.descripcion() == null || linea.descripcion().isBlank()
                            ? articulo.getProducto().getNombre() : linea.descripcion(),
                    articulo.getId(),
                    linea.cantidad(),
                    // Total de la línea: 3 cajas x 18,00 = 54,00. 4 decimales, como NUMERIC(12,4).
                    linea.importe().multiply(linea.cantidad()).setScale(4, RoundingMode.HALF_UP)));
        }
        // Solo para el resumen: a qué formatos ya se les había apuntado precio ese día.
        for (Integer id : idsArticulo) {
            if (precioRepository.findByArticuloIdAndProveedorIdAndFecha(id, proveedor.getId(), r.fecha()).isPresent()) {
                c.preciosActualizados++;
            } else {
                c.preciosNuevos++;
            }
        }
        // Guarda el documento como compra confirmada; los precios salen de ella.
        compras.registrar(new RegistroCompras.Compra(proveedor.getId(), r.numeroDocumento(), r.fecha(), compradas));
        return new ConfirmarLecturaResponse(c.preciosNuevos, c.preciosActualizados, c.formatosCreados,
                c.productosCreados, c.proveedorCreado);
    }

    /** Contadores del resumen. Clase mutable pequeña: más clara que varias variables sueltas. */
    private static final class Contador {
        int preciosNuevos, preciosActualizados, formatosCreados, productosCreados;
        boolean proveedorCreado;
    }

    private Proveedor resolverProveedor(ConfirmarLecturaRequest.ProveedorElegido p, Contador c) {
        if (p.id() != null) {
            return proveedorRepository.findById(p.id())
                    .orElseThrow(() -> new ReferenciaInvalidaException("proveedor.id", "No existe el proveedor con id " + p.id()));
        }
        if (p.nombreNuevo() == null || p.nombreNuevo().isBlank() || p.tipoNuevo() == null) {
            throw new ReferenciaInvalidaException("proveedor", "Elige un proveedor o indica nombre y tipo del nuevo");
        }
        String nombre = p.nombreNuevo().trim();
        // Si ya existe uno con ese nombre se reutiliza: así no se repiten los "Makro" duplicados.
        return proveedorRepository.findFirstByNombreIgnoreCase(nombre).orElseGet(() -> {
            c.proveedorCreado = true;
            return proveedorRepository.save(new Proveedor(nombre, p.tipoNuevo()));
        });
    }

    private Articulo resolverArticulo(LineaConfirmada linea, String ruta, Contador c) {
        if (linea.idArticulo() != null) {
            return articuloRepository.findById(linea.idArticulo())
                    .orElseThrow(() -> new ReferenciaInvalidaException(ruta + ".idArticulo",
                            "No existe el formato con id " + linea.idArticulo()));
        }
        NuevoFormato f = linea.nuevoFormato();
        if (f == null) {
            throw new ReferenciaInvalidaException(ruta, "Elige un formato existente o crea uno nuevo");
        }
        Producto producto = resolverProducto(f, ruta + ".nuevoFormato", c);
        producto.adoptarUnidad(f.unidadMedida(), ruta + ".nuevoFormato.unidadMedida");
        c.formatosCreados++;
        return articuloRepository.save(new Articulo(producto, f.envase().trim(), f.unidadesPorFormato(),
                f.contenidoPorUnidad(), f.unidadMedida()));
    }

    private Producto resolverProducto(NuevoFormato f, String ruta, Contador c) {
        if (f.idProducto() != null) {
            return productoRepository.findById(f.idProducto())
                    .orElseThrow(() -> new ReferenciaInvalidaException(ruta + ".idProducto",
                            "No existe el producto con id " + f.idProducto()));
        }
        if (f.nombreProductoNuevo() == null || f.nombreProductoNuevo().isBlank()) {
            throw new ReferenciaInvalidaException(ruta + ".nombreProductoNuevo", "Indica el producto");
        }
        String nombre = f.nombreProductoNuevo().trim();
        return productoRepository.findFirstByNombreIgnoreCase(nombre).orElseGet(() -> {
            if (f.idTipoIva() == null) {
                throw new ReferenciaInvalidaException(ruta + ".idTipoIva", "Indica el IVA del producto nuevo");
            }
            TipoIva iva = tipoIvaRepository.findById(f.idTipoIva())
                    .orElseThrow(() -> new ReferenciaInvalidaException(ruta + ".idTipoIva", "Tipo de IVA no válido"));
            c.productosCreados++;
            return productoRepository.save(new Producto(nombre, iva, f.categoria()));
        });
    }

    // =====================================================================
    // Utilidades
    // =====================================================================

    private static <T> Map<Integer, T> porId(List<T> lista, Function<T, Integer> id) {
        // TreeMap: ordenado por id, así el texto del catálogo es siempre igual.
        return lista.stream().collect(Collectors.toMap(id, x -> x, (a, b) -> a, java.util.TreeMap::new));
    }

    private static String vacioANull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String recortar(String s, int maximo) {
        return s == null || s.length() <= maximo ? s : s.substring(0, maximo).trim();
    }

    /** Cantidad comprada con 3 decimales; null si la IA no la pudo leer: la pone la persona. */
    private static BigDecimal cantidad(double valor) {
        BigDecimal c = noNegativo(valor).setScale(3, RoundingMode.HALF_UP);
        return c.signum() == 0 ? null : c;
    }

    private static BigDecimal noNegativo(double valor) {
        return BigDecimal.valueOf(Math.max(0, valor));
    }

    private static com.barcostes.bar_costes.catalogo.CategoriaProducto categoria(String texto) {
        try {
            return texto == null || texto.isBlank() ? com.barcostes.bar_costes.catalogo.CategoriaProducto.OTROS
                    : com.barcostes.bar_costes.catalogo.CategoriaProducto.valueOf(texto);
        } catch (IllegalArgumentException e) {
            return com.barcostes.bar_costes.catalogo.CategoriaProducto.OTROS;
        }
    }

    private static UnidadMedida unidad(String texto) {
        try {
            return texto == null || texto.isBlank() ? null : UnidadMedida.valueOf(texto);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static LocalDate fecha(String texto) {
        try {
            return texto == null || texto.isBlank() ? null : LocalDate.parse(texto);
        } catch (DateTimeParseException e) {
            return null; // fecha ilegible: la persona la pondrá en la revisión
        }
    }
}
