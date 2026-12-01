package com.barcostes.bar_costes.catalogo;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/precios")
public class PrecioController {

    private final PrecioService service;

    public PrecioController(PrecioService service) {
        this.service = service;
    }

    /**
     * POST /api/precios
     *  - 201 Created: precio guardado.
     *  - 400 Bad Request: datos no válidos o articulo/proveedor inexistente.
     *  - 409 Conflict: ya hay un precio para ese (articulo, proveedor, fecha).
     *
     * Nota: la cabecera Location apunta a /api/precios/{id}, que aún no tiene GET;
     * se puede añadir cuando haga falta consultar precios.
     */
    @PostMapping
    public ResponseEntity<PrecioResponse> crear(@Valid @RequestBody PrecioRequest request) {
        PrecioResponse creado = service.crear(request);
        return ResponseEntity.created(URI.create("/api/precios/" + creado.id())).body(creado);
    }
}
