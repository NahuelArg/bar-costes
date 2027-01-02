package com.barcostes.bar_costes.compras.domain.port;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.barcostes.bar_costes.compras.domain.model.Albaran;
import com.barcostes.bar_costes.compras.domain.model.EstadoAlbaran;

/**
 * Puerto de salida (driven port): lo que el caso de uso necesita para guardar y leer
 * albaranes, sin saber que detrás hay JPA y PostgreSQL. El adaptador está en infrastructure/persistence.
 */
public interface AlbaranRepositoryPort {

    Optional<Albaran> buscar(int id);

    /** Más recientes primero. estado null = todos. */
    List<Albaran> listar(EstadoAlbaran estado);

    /** ¿Hay ya un documento de ese proveedor con ese número (sin contar los anulados)? */
    boolean existeDocumento(int idProveedor, String numeroDocumento);

    /** Compras confirmadas de un proveedor en un día. */
    List<Albaran> confirmados(int idProveedor, LocalDate fecha);

    /**
     * Inserta un borrador recién leído junto con la respuesta cruda de la IA (auditoría).
     * La extracción no forma parte del dominio: solo se guarda para analizarla después.
     */
    Albaran guardarNuevo(Albaran borrador, String extraccionIa);

    /**
     * Inserta (sin id) o actualiza (con id). Devuelve el albarán como quedó en la BD:
     * con id y con la versión nueva. Si otra pantalla lo cambió entre medias, la
     * persistencia lanza un error de concurrencia (409).
     */
    Albaran guardar(Albaran albaran);
}
