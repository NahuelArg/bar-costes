package com.barcostes.bar_costes.compras.infrastructure.persistence;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.barcostes.bar_costes.compras.domain.model.Albaran;
import com.barcostes.bar_costes.compras.domain.model.EstadoAlbaran;
import com.barcostes.bar_costes.compras.domain.model.LineaAlbaran;
import com.barcostes.bar_costes.compras.domain.port.AlbaranRepositoryPort;

/**
 * Adaptador (adapter) del puerto AlbaranRepositoryPort con JPA. Traduce dominio <-> entidades.
 * Las transacciones las abre el caso de uso (application/). El @Transactional de guardar()
 * se une a esa transacción (REQUIRED); solo abre una propia si se llama sin ninguna (tests).
 */
@Component
class AlbaranPersistenceAdapter implements AlbaranRepositoryPort {

    private final AlbaranJpaRepository repository;
    private final EntityManager em;
    private final Clock clock;

    AlbaranPersistenceAdapter(AlbaranJpaRepository repository, EntityManager em, Clock clock) {
        this.repository = repository;
        this.em = em;
        this.clock = clock;
    }

    @Override
    public Optional<Albaran> buscar(int id) {
        return repository.buscarConLineas(id).map(AlbaranPersistenceAdapter::aDominio);
    }

    @Override
    public List<Albaran> listar(EstadoAlbaran estado) {
        return repository.listarConLineas(estado).stream().map(AlbaranPersistenceAdapter::aDominio).toList();
    }

    @Override
    public boolean existeDocumento(int idProveedor, String numeroDocumento) {
        return repository.existsByIdProveedorAndNumeroDocumentoIgnoreCaseAndEstadoNot(
                idProveedor, numeroDocumento, EstadoAlbaran.ANULADO);
    }

    @Override
    public List<Albaran> confirmados(int idProveedor, LocalDate fecha) {
        return repository.findByIdProveedorAndFechaAndEstado(idProveedor, fecha, EstadoAlbaran.CONFIRMADO)
                .stream().map(AlbaranPersistenceAdapter::aDominio).toList();
    }

    @Override
    @Transactional
    public Albaran guardar(Albaran albaran) {
        AlbaranJpaEntity e = albaran.getId()
                .map(id -> cargarMismaVersion(id, albaran.getVersion()))
                .orElseGet(this::nuevaEntidad);
        return volcar(albaran, e);
    }

    private Albaran volcar(Albaran albaran, AlbaranJpaEntity e) {
        e.idProveedor = albaran.getCabecera().idProveedor();
        e.numeroDocumento = albaran.getCabecera().numeroDocumento();
        e.fecha = albaran.getCabecera().fecha();
        e.totalDocumento = albaran.getCabecera().totalDocumento();
        e.estado = albaran.getEstado();
        e.confirmadoEn = albaran.getConfirmadoEn().orElse(null);
        sincronizarLineas(e, albaran.getLineas());
        // saveAndFlush: el UPDATE con "AND version = ?" se ejecuta YA, dentro del caso de uso.
        // Si otra transacción ganó, el error salta aquí y no después de proyectar precios.
        return aDominio(repository.saveAndFlush(e));
    }

    @Override
    public Albaran guardarNuevo(Albaran borrador, String extraccionIa) {
        if (borrador.getId().isPresent()) {
            throw new IllegalArgumentException("El albarán ya está guardado");
        }
        AlbaranJpaEntity e = nuevaEntidad();
        e.extraccionIa = extraccionIa;
        return volcar(borrador, e);
    }

    private AlbaranJpaEntity nuevaEntidad() {
        AlbaranJpaEntity e = new AlbaranJpaEntity();
        e.creadoEn = clock.instant();
        return e;
    }

    /**
     * La versión que leyó el cliente tiene que ser la que hay en la BD. Si no, alguien
     * guardó entre medias: 409 en lugar de pisar sus cambios (lost update).
     */
    private AlbaranJpaEntity cargarMismaVersion(int id, int versionLeida) {
        AlbaranJpaEntity e = repository.buscarConLineas(id).orElseThrow();
        if (e.version != versionLeida) {
            throw new ObjectOptimisticLockingFailureException(AlbaranJpaEntity.class, id);
        }
        /*
         * Sube la versión SIEMPRE, aunque solo cambien las líneas. Hibernate solo la sube
         * cuando cambia una columna de la propia tabla albaran: corregir solo una línea no
         * la tocaría, y dos pantallas podrían pisarse las líneas sin enterarse (lo detectó
         * AlbaranConcurrenciaTest). PESSIMISTIC_FORCE_INCREMENT hace ya el
         * "UPDATE ... SET version = version + 1 WHERE id = ? AND version = ?" y bloquea la
         * fila hasta el final de la transacción: la otra pantalla espera y después recibe 409.
         */
        em.lock(e, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
        return e;
    }

    /**
     * Actualiza las líneas EN SU SITIO por número de línea, en lugar de borrar todas e
     * insertarlas de nuevo: Hibernate ejecuta los INSERT antes que los DELETE, y la
     * restricción UNIQUE (id_albaran, numero_linea) fallaría con la línea 1 "repetida".
     */
    private static void sincronizarLineas(AlbaranJpaEntity e, List<LineaAlbaran> lineas) {
        Map<Integer, AlbaranLineaJpaEntity> existentes = new HashMap<>();
        e.lineas.forEach(l -> existentes.put((int) l.numeroLinea, l));
        Set<Integer> nuevas = lineas.stream().map(LineaAlbaran::numeroLinea).collect(Collectors.toSet());
        e.lineas.removeIf(l -> !nuevas.contains((int) l.numeroLinea));
        for (LineaAlbaran l : lineas) {
            AlbaranLineaJpaEntity le = existentes.get(l.numeroLinea());
            if (le == null) {
                le = new AlbaranLineaJpaEntity(e);
                e.lineas.add(le);
            }
            le.numeroLinea = (short) l.numeroLinea();
            le.descripcionOriginal = l.descripcionOriginal();
            le.idArticulo = l.idArticulo();
            le.propuestaIa = l.propuestaIa();
            le.cantidad = l.cantidad();
            le.importe = l.importe();
        }
    }

    private static Albaran aDominio(AlbaranJpaEntity e) {
        List<LineaAlbaran> lineas = e.lineas.stream()
                .map(l -> new LineaAlbaran(l.numeroLinea, l.descripcionOriginal, l.idArticulo, l.cantidad, l.importe,
                        l.propuestaIa))
                .toList();
        return Albaran.reconstruir(e.id,
                new Albaran.Cabecera(e.idProveedor, e.numeroDocumento, e.fecha, e.totalDocumento),
                lineas, e.estado, e.confirmadoEn, e.version);
    }
}
