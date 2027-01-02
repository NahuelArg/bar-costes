package com.barcostes.bar_costes.catalogo;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/** Mismo patrón que ArticuloController: ver allí la explicación detallada. */
@RestController
@RequestMapping("/api/productos")
public class ProductoController {

    private final ProductoService service;

    public ProductoController(ProductoService service) {
        this.service = service;
    }

    /** GET /api/productos -> 200 OK con la lista. */
    @GetMapping
    public List<ProductoResponse> listar() {
        return service.listar();
    }

    /** POST /api/productos -> 201 Created + cabecera Location; 400 si los datos no son válidos. */
    @PostMapping
    public ResponseEntity<ProductoResponse> crear(@Valid @RequestBody ProductoRequest request) {
        ProductoResponse creado = service.crear(request);
        return ResponseEntity.created(URI.create("/api/productos/" + creado.id())).body(creado);
    }

    /**
     * PUT /api/productos/{id}/merma -> 200 con el producto actualizado.
     * PUT porque sustituye un valor completo y es idempotente (idempotent): enviar
     * la misma petición dos veces deja el mismo resultado.
     */
    @PutMapping("/{id}/merma")
    public ProductoResponse cambiarMerma(@PathVariable Integer id, @Valid @RequestBody MermaRequest request) {
        return service.cambiarMerma(id, request);
    }

    /**
     * PUT /api/productos/{id}/unidades-por-kilo -> 200. "De 1 kg salen 25 tiras": permite
     * gastar por unidades un producto que se compra al peso. 400 si no se compra por kilo.
     */
    @PutMapping("/{id}/unidades-por-kilo")
    public ProductoResponse indicarUnidadesPorKilo(@PathVariable Integer id,
                                                   @Valid @RequestBody UnidadesPorKiloRequest request) {
        return service.indicarUnidadesPorKilo(id, request);
    }

    /** DELETE -> 204; 409 si alguna ración o receta lo cuenta por unidades. */
    @DeleteMapping("/{id}/unidades-por-kilo")
    public ResponseEntity<Void> quitarUnidadesPorKilo(@PathVariable Integer id) {
        service.quitarUnidadesPorKilo(id);
        return ResponseEntity.noContent().build();
    }

    /** GET /{id} -> 200 con el recurso, o 404 si no existe. */
    @GetMapping("/{id}")
    public ProductoResponse obtener(@PathVariable Integer id) {
        return service.obtener(id);
    }

    /** PUT /{id} -> 200 con el recurso actualizado. Mismas validaciones que el POST. */
    @PutMapping("/{id}")
    public ProductoResponse actualizar(@PathVariable Integer id, @Valid @RequestBody ProductoRequest request) {
        return service.actualizar(id, request);
    }

    /** DELETE /{id} -> 204 sin cuerpo; 404 si no existe; 409 si tiene artículos o se usa en una receta. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> borrar(@PathVariable Integer id) {
        service.borrar(id);
        return ResponseEntity.noContent().build();
    }
}
