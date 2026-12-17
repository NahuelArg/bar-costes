package com.barcostes.bar_costes.catalogo;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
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

    /**
     * GET /api/precios?idArticulo=1&idProveedor=2 -> historial, más recientes primero.
     * @RequestParam(required = false): los filtros son opcionales (query parameters).
     * Sin filtros devuelve todos los precios.
     */
    @GetMapping
    public List<PrecioResponse> listar(@RequestParam(required = false) Integer idArticulo,
                                       @RequestParam(required = false) Integer idProveedor) {
        return service.listar(idArticulo, idProveedor);
    }

    @GetMapping("/{id}")
    public PrecioResponse obtener(@PathVariable Integer id) {
        return service.obtener(id);
    }

    /** PUT /{id} -> 200; 409 si choca con otro precio del mismo articulo, proveedor y fecha. */
    @PutMapping("/{id}")
    public PrecioResponse actualizar(@PathVariable Integer id, @Valid @RequestBody PrecioRequest request) {
        return service.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> borrar(@PathVariable Integer id) {
        service.borrar(id);
        return ResponseEntity.noContent().build();
    }
}
