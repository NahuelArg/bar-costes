package com.barcostes.bar_costes.costes;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Va aparte de GET /api/productos porque el precio es un cálculo de "costes": el paquete
 * costes depende de catalogo, y nunca al revés (evitamos un ciclo entre paquetes).
 */
@RestController
@RequestMapping("/api/productos")
public class UltimosPreciosController {

    private final UltimosPreciosService service;

    public UltimosPreciosController(UltimosPreciosService service) {
        this.service = service;
    }

    /** GET /api/productos/ultimos-precios -> 200 con una fila por producto que tenga precio. */
    @GetMapping("/ultimos-precios")
    public List<UltimoPrecioResponse> listar() {
        return service.listar();
    }
}
