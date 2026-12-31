package com.barcostes.bar_costes.compras.infrastructure.persistence;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

interface AlbaranLineaJpaRepository extends JpaRepository<AlbaranLineaJpaEntity, Integer> {

    List<AlbaranLineaJpaEntity> findByAlbaranIdOrderByNumeroLineaAsc(Integer idAlbaran);
}
