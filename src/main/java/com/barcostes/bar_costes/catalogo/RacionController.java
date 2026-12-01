package com.barcostes.bar_costes.catalogo;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/**
 * Raciones como sub-recurso (sub-resource) de un producto:
 *   GET    /api/productos/{idProducto}/raciones
 *   POST   /api/productos/{idProducto}/raciones
 *   GET    /api/productos/{idProducto}/raciones/{idRacion}
 *   PUT    /api/productos/{idProducto}/raciones/{idRacion}
 *   DELETE /api/productos/{idProducto}/raciones/{idRacion}
 * La URL expresa la relación: una ración siempre pertenece a un producto.
 */
@RestController
@RequestMapping("/api/productos/{idProducto}/raciones")
public class RacionController {

    private final RacionService service;

    public RacionController(RacionService service) {
        this.service = service;
    }

    @GetMapping
    public List<RacionResponse> listar(@PathVariable Integer idProducto) {
        return service.listar(idProducto);
    }

    @PostMapping
    public ResponseEntity<RacionResponse> crear(@PathVariable Integer idProducto,
                                                @Valid @RequestBody RacionRequest request) {
        RacionResponse creada = service.crear(idProducto, request);
        return ResponseEntity
                .created(URI.create("/api/productos/" + idProducto + "/raciones/" + creada.id()))
                .body(creada);
    }

    @GetMapping("/{idRacion}")
    public RacionResponse obtener(@PathVariable Integer idProducto, @PathVariable Integer idRacion) {
        return service.obtener(idProducto, idRacion);
    }

    /** PUT -> 200; 409 si el nombre nuevo ya lo usa otra ración del producto. */
    @PutMapping("/{idRacion}")
    public RacionResponse actualizar(@PathVariable Integer idProducto, @PathVariable Integer idRacion,
                                     @Valid @RequestBody RacionRequest request) {
        return service.actualizar(idProducto, idRacion, request);
    }

    /** 204 No Content: el borrado fue bien y no hay nada que devolver en el cuerpo. */
    @DeleteMapping("/{idRacion}")
    public ResponseEntity<Void> borrar(@PathVariable Integer idProducto, @PathVariable Integer idRacion) {
        service.borrar(idProducto, idRacion);
        return ResponseEntity.noContent().build();
    }
}
