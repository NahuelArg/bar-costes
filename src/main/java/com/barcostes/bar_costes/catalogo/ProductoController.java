package com.barcostes.bar_costes.catalogo;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/productos")
public class ProductoController {
        private final ProductoService service;

        public ProductoController(ProductoService service){
            this.service = service;
        }

        @GetMapping
        public List<ProductoResponse> listar() {
            return service.listar();
        }

}
