package com.barcostes.bar_costes.catalogo;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/** Mismo patrón que ArticuloController: ver allí la explicación detallada. */
@RestController
@RequestMapping("/api/proveedores")
public class ProveedorController {

    private final ProveedorService service;

    public ProveedorController(ProveedorService service) {
        this.service = service;
    }

    /** GET /api/proveedores -> 200 OK con la lista. */
    @GetMapping
    public List<ProveedorResponse> listar() {
        return service.listar();
    }

    /** POST /api/proveedores -> 201 Created + cabecera Location; 400 si los datos no son válidos. */
    @PostMapping
    public ResponseEntity<ProveedorResponse> crear(@Valid @RequestBody ProveedorRequest request) {
        ProveedorResponse creado = service.crear(request);
        return ResponseEntity.created(URI.create("/api/proveedores/" + creado.id())).body(creado);
    }
}
