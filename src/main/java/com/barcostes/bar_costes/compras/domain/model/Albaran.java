package com.barcostes.bar_costes.compras.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.barcostes.bar_costes.shared.domain.ReglaDeNegocioException;

/**
 * Albarán o ticket de un proveedor. Aggregate root (raíz de agregado): las líneas solo
 * se cambian a través del albarán, así las reglas se comprueban en UN sitio.
 *
 * Java puro: ni JPA ni Spring. La persistencia la hará un adaptador en infrastructure/.
 *
 * Reglas:
 *  - Solo un BORRADOR_IA se puede corregir, confirmar o anular. Lo demás -> ReglaDeNegocioException (409).
 *  - Para confirmar: proveedor, fecha, al menos una línea y TODAS las líneas con artículo.
 *  - Una vez CONFIRMADO es inmutable: es la verdad de lo que se compró.
 */
public class Albaran {

    /** Lo que se puede corregir de la cabecera. Un record para no pasar 4 parámetros sueltos. */
    public record Cabecera(Integer idProveedor, String numeroDocumento, LocalDate fecha, BigDecimal totalDocumento) {
        public Cabecera {
            if (totalDocumento != null && totalDocumento.signum() < 0) {
                throw new IllegalArgumentException("totalDocumento no puede ser negativo");
            }
            if (numeroDocumento != null) {
                numeroDocumento = numeroDocumento.isBlank() ? null : numeroDocumento.trim();
            }
        }
    }

    private final Integer id;          // null hasta que se guarda
    private Cabecera cabecera;
    private List<LineaAlbaran> lineas;
    private EstadoAlbaran estado;
    private Instant confirmadoEn;
    private final int version;         // la lleva y la comprueba la persistencia (optimistic locking)

    private Albaran(Integer id, Cabecera cabecera, List<LineaAlbaran> lineas, EstadoAlbaran estado,
                    Instant confirmadoEn, int version) {
        this.id = id;
        this.cabecera = Objects.requireNonNull(cabecera, "cabecera");
        this.lineas = validarLineas(lineas);
        this.estado = Objects.requireNonNull(estado, "estado");
        this.confirmadoEn = confirmadoEn;
        this.version = version;
    }

    /** Lo que acaba de leer la IA. Siempre empieza en BORRADOR_IA. */
    public static Albaran nuevoBorrador(Cabecera cabecera, List<LineaAlbaran> lineas) {
        return new Albaran(null, cabecera, lineas, EstadoAlbaran.BORRADOR_IA, null, 0);
    }

    /** Para que el adaptador de persistencia lo reconstruya desde la BD. No aplica reglas de transición. */
    public static Albaran reconstruir(Integer id, Cabecera cabecera, List<LineaAlbaran> lineas,
                                      EstadoAlbaran estado, Instant confirmadoEn, int version) {
        return new Albaran(id, cabecera, lineas, estado, confirmadoEn, version);
    }

    /**
     * La persona corrige lo que leyó la IA. Sustituye cabecera y líneas enteras (semántica PUT).
     * La propuesta de la IA de cada línea se conserva (por número de línea): el cliente no la envía.
     */
    public void corregir(Cabecera nuevaCabecera, List<LineaAlbaran> nuevasLineas) {
        exigirBorrador("corregir");
        Map<Integer, String> propuestas = new HashMap<>();
        lineas.stream().filter(l -> l.propuestaIa() != null)
                .forEach(l -> propuestas.put(l.numeroLinea(), l.propuestaIa()));
        this.cabecera = Objects.requireNonNull(nuevaCabecera, "cabecera");
        this.lineas = validarLineas(Objects.requireNonNull(nuevasLineas, "lineas").stream()
                .map(l -> l.propuestaIa() == null && propuestas.containsKey(l.numeroLinea())
                        ? l.conPropuesta(propuestas.get(l.numeroLinea())) : l)
                .toList());
    }

    /**
     * Confirma el albarán. Recoge TODOS los problemas antes de fallar, para que la pantalla
     * los enseñe de una vez y no uno por uno.
     *
     * @param ahora instante de la confirmación (viene del Clock inyectable: testeable)
     */
    public void confirmar(Instant ahora) {
        exigirBorrador("confirmar");
        List<String> faltan = new ArrayList<>();
        if (cabecera.idProveedor() == null) {
            faltan.add("falta el proveedor");
        }
        if (cabecera.fecha() == null) {
            faltan.add("falta la fecha");
        }
        if (lineas.isEmpty()) {
            faltan.add("no tiene líneas");
        }
        lineas.stream()
                .filter(l -> l.idArticulo() == null)
                .forEach(l -> faltan.add("la línea " + l.numeroLinea() + " ('" + l.descripcionOriginal()
                        + "') no tiene formato del catálogo"));
        if (!faltan.isEmpty()) {
            throw new AlbaranIncompletoException(faltan);
        }
        this.estado = EstadoAlbaran.CONFIRMADO;
        this.confirmadoEn = Objects.requireNonNull(ahora, "ahora");
    }

    /** Descarta un borrador. Uno confirmado no se anula aquí: ya movió precios (se verá en otro PR). */
    public void anular() {
        exigirBorrador("anular");
        this.estado = EstadoAlbaran.ANULADO;
    }

    /**
     * ¿Tiene exactamente las mismas líneas (formato, cantidad e importe), en cualquier orden?
     * Sirve para reconocer un ticket subido dos veces cuando no lleva número.
     */
    public boolean mismasLineasQue(Albaran otro) {
        return huellas().equals(otro.huellas());
    }

    private record Huella(Integer idArticulo, BigDecimal cantidad, BigDecimal importe) {
    }

    /** Cuántas veces aparece cada línea. stripTrailingZeros: para equals(), 3 y 3.0000 son distintos. */
    private Map<Huella, Long> huellas() {
        return lineas.stream().collect(Collectors.groupingBy(l -> new Huella(l.idArticulo(),
                l.cantidad().stripTrailingZeros(), l.importe().stripTrailingZeros()), Collectors.counting()));
    }

    /** Suma de las líneas, IVA incluido. */
    public BigDecimal sumaLineas() {
        return lineas.stream().map(LineaAlbaran::importe).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Diferencia entre el total impreso y la suma de líneas (vacío si no hay total).
     * No bloquea la confirmación: es un AVISO (la IA pudo saltarse una línea, o hay portes).
     */
    public Optional<BigDecimal> descuadre() {
        return Optional.ofNullable(cabecera.totalDocumento()).map(total -> total.subtract(sumaLineas()));
    }

    private void exigirBorrador(String accion) {
        if (estado != EstadoAlbaran.BORRADOR_IA) {
            throw new ReglaDeNegocioException("No se puede " + accion + " el albarán: ya está " + estado);
        }
    }

    private static List<LineaAlbaran> validarLineas(List<LineaAlbaran> lineas) {
        Objects.requireNonNull(lineas, "lineas");
        Set<Integer> numeros = new HashSet<>();
        for (LineaAlbaran l : lineas) {
            if (!numeros.add(l.numeroLinea())) {
                throw new IllegalArgumentException("numeroLinea repetido: " + l.numeroLinea());
            }
        }
        return List.copyOf(lineas);   // copia inmutable: nadie la cambia desde fuera
    }

    public Optional<Integer> getId() { return Optional.ofNullable(id); }
    public Cabecera getCabecera() { return cabecera; }
    public List<LineaAlbaran> getLineas() { return lineas; }
    public EstadoAlbaran getEstado() { return estado; }
    public Optional<Instant> getConfirmadoEn() { return Optional.ofNullable(confirmadoEn); }
    public int getVersion() { return version; }
}
