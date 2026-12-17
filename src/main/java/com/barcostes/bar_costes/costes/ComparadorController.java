package com.barcostes.bar_costes.costes;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * La URL cuelga de /api/productos porque el comparador es una vista de un producto
 * (sub-recurso, sub-resource). El código vive en el paquete "costes" porque es otra
 * funcionalidad: organizamos por funcionalidad (package by feature), no por URL.
 */
@RestController
@RequestMapping("/api/productos")
public class ComparadorController {

    private final ComparadorService service;

    public ComparadorController(ComparadorService service) {
        this.service = service;
    }

    /**
     * GET /api/productos/{id}/comparador
     *  - 200: filas con el precio vigente de cada (articulo, proveedor) y sus costes.
     *         Lista vacía si el producto aún no tiene precios vigentes.
     *  - 404: el producto no existe.
     */
    @GetMapping("/{id}/comparador")
    public ComparadorResponse comparar(@PathVariable Integer id) {
        return service.comparar(id);
    }
}
