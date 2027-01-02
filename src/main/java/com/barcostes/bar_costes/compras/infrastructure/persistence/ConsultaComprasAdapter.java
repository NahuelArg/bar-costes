package com.barcostes.bar_costes.compras.infrastructure.persistence;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Component;

import com.barcostes.bar_costes.compras.domain.model.LineaComprada;
import com.barcostes.bar_costes.compras.domain.port.ConsultaComprasPort;

@Component
class ConsultaComprasAdapter implements ConsultaComprasPort {

    private final AlbaranJpaRepository repository;

    ConsultaComprasAdapter(AlbaranJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<LineaComprada> lineasCompradas(LocalDate desde, LocalDate hasta) {
        return repository.lineasCompradas(desde, hasta).stream().map(LineaCompradaFila::aDominio).toList();
    }
}
