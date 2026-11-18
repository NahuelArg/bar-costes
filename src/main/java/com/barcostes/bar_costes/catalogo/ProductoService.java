package com.barcostes.bar_costes.catalogo;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductoService {

        private final ProductoRepository repository;

        public ProductoService(ProductoRepository repository){
            this.repository = repository;

        }

        @Transactional(readOnly = true)
        public List<ProductoResponse> listar(){
            return repository.findAll().stream()
                    .map(ProductoResponse::from)
                    .toList();
        }

}
