package com.barcostes.bar_costes.compras.application;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.barcostes.bar_costes.comun.RecursoNoEncontradoException;
import com.barcostes.bar_costes.comun.ReferenciaInvalidaException;
import com.barcostes.bar_costes.compras.domain.model.Albaran;
import com.barcostes.bar_costes.compras.domain.model.Albaran.Cabecera;
import com.barcostes.bar_costes.compras.domain.model.EstadoAlbaran;
import com.barcostes.bar_costes.compras.domain.model.LineaAlbaran;
import com.barcostes.bar_costes.compras.domain.port.AlbaranRepositoryPort;
import com.barcostes.bar_costes.compras.domain.port.CatalogoComprasPort;
import com.barcostes.bar_costes.compras.domain.port.ExtractorReciboPort;
import com.barcostes.bar_costes.compras.domain.port.ExtractorReciboPort.ReciboExtraido;
import com.barcostes.bar_costes.compras.domain.port.ProyeccionPreciosPort;

/**
 * Casos de uso de compras (capa application). Orquesta: carga el albarán, le pide al
 * dominio que aplique la regla y guarda. Aquí viven @Service y @Transactional; las reglas
 * de negocio NO: están en Albaran.
 */
@Service
public class AlbaranService {

    private final AlbaranRepositoryPort albaranes;
    private final ExtractorReciboPort extractor;
    private final CatalogoComprasPort catalogo;
    private final ProyeccionPreciosPort precios;
    private final Clock clock;

    public AlbaranService(AlbaranRepositoryPort albaranes, ExtractorReciboPort extractor,
                          CatalogoComprasPort catalogo, ProyeccionPreciosPort precios, Clock clock) {
        this.albaranes = albaranes;
        this.extractor = extractor;
        this.catalogo = catalogo;
        this.precios = precios;
        this.clock = clock;
    }

    /** Resultado de confirmar: el albarán y cuántos precios se tocaron (para el resumen en pantalla). */
    public record Confirmacion(Albaran albaran, int preciosActualizados) {
    }

    /**
     * Sube la foto o el PDF: la IA lo lee y se guarda como BORRADOR_IA.
     *
     * Dos fases a propósito: la IA tarda varios segundos y se llama FUERA de la
     * transacción (no hay conexión a la BD ocupada mientras tanto). Después, el
     * guardado sí va en una transacción corta (la del repositorio).
     */
    public Albaran subir(byte[] contenido, String tipoMime) {
        ReciboExtraido r = extractor.extraer(contenido, tipoMime);
        int n = 1;
        List<LineaAlbaran> lineas = new ArrayList<>();
        for (var l : r.lineas()) {
            lineas.add(new LineaAlbaran(n++, l.descripcion(), l.idArticulo(), l.cantidad(), l.importe(),
                    l.propuestaJson()));
        }
        Albaran borrador = Albaran.nuevoBorrador(new Cabecera(r.idProveedor(), null, r.fecha(), null), lineas);
        return albaranes.guardarNuevo(borrador, r.extraccionJson());
    }

    @Transactional(readOnly = true)
    public Albaran obtener(int id) {
        return buscar(id);
    }

    @Transactional(readOnly = true)
    public List<Albaran> listar(EstadoAlbaran estado) {
        return albaranes.listar(estado);
    }

    /**
     * Corrige un borrador. versionLeida es la que tenía la pantalla al cargarlo: si no
     * coincide con la de la BD, otra pantalla guardó antes y se responde 409.
     */
    @Transactional
    public Albaran corregir(int id, int versionLeida, Cabecera cabecera, List<LineaAlbaran> lineas) {
        Albaran a = buscarVersion(id, versionLeida);
        comprobarReferencias(cabecera.idProveedor(), lineas);
        a.corregir(cabecera, lineas);
        return albaranes.guardar(a);
    }

    /**
     * Confirma y proyecta los precios en la MISMA transacción: o se hace todo o nada.
     *
     * Doble clic: el segundo encuentra el albarán CONFIRMADO y el dominio lo rechaza (409).
     * Dos clics A LA VEZ: los dos leen BORRADOR_IA, pero solo uno puede hacer el UPDATE
     * con su versión; el otro recibe un error de concurrencia (409) antes de tocar precios.
     */
    @Transactional
    public Confirmacion confirmar(int id) {
        Albaran a = buscar(id);
        a.confirmar(clock.instant());            // reglas del dominio: estado y datos completos
        comprobarReferencias(a.getCabecera().idProveedor(), a.getLineas());
        Albaran guardado = albaranes.guardar(a); // aquí se decide quién gana si hay dos a la vez
        return new Confirmacion(guardado, precios.proyectar(guardado));
    }

    @Transactional
    public Albaran anular(int id) {
        Albaran a = buscar(id);
        a.anular();
        return albaranes.guardar(a);
    }

    private Albaran buscar(int id) {
        return albaranes.buscar(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el albarán con id " + id));
    }

    private Albaran buscarVersion(int id, int versionLeida) {
        Albaran a = buscar(id);
        if (a.getVersion() != versionLeida) {
            throw new AlbaranModificadoException(id);
        }
        return a;
    }

    /** Proveedor y formatos tienen que existir (un id borrado o inventado -> 400 con el campo). */
    private void comprobarReferencias(Integer idProveedor, List<LineaAlbaran> lineas) {
        if (idProveedor != null && !catalogo.existeProveedor(idProveedor)) {
            throw new ReferenciaInvalidaException("idProveedor", "No existe el proveedor con id " + idProveedor);
        }
        List<Integer> ids = lineas.stream().map(LineaAlbaran::idArticulo).filter(Objects::nonNull).toList();
        Set<Integer> faltan = new TreeSet<>(catalogo.articulosInexistentes(ids));
        if (!faltan.isEmpty()) {
            throw new ReferenciaInvalidaException("lineas.idArticulo", "No existen los formatos con id " + faltan);
        }
    }
}
