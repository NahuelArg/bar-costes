package com.barcostes.bar_costes.costes;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.barcostes.bar_costes.catalogo.PrecioRepository;

/** Último precio pagado de cada producto, para verlo junto al nombre en el catálogo. */
@Service
public class UltimosPreciosService {

    private final PrecioRepository precioRepository;
    private final Clock clock;

    public UltimosPreciosService(PrecioRepository precioRepository, Clock clock) {
        this.precioRepository = precioRepository;
        this.clock = clock;
    }

    /** Los productos sin ningún precio (o solo con precios futuros) no aparecen en la lista. */
    @Transactional(readOnly = true)
    public List<UltimoPrecioResponse> listar() {
        return precioRepository.findUltimoDeCadaProductoHasta(LocalDate.now(clock)).stream()
                .map(UltimoPrecioResponse::from)
                .toList();
    }
}
