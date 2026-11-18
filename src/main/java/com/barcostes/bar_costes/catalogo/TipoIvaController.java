package com.barcostes.bar_costes.catalogo;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tipos-iva")

public class TipoIvaController {

    private final TipoIvaRepository repository;

    public TipoIvaController(TipoIvaRepository repository){
        this.repository = repository;
    }

    @GetMapping
    public  List<TipoIvaResponse> listar(){
        return repository.findAll().stream()
                .map(TipoIvaResponse::from)
                .toList();
    }
}
