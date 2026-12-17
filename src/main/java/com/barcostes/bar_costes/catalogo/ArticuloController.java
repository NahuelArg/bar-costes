package com.barcostes.bar_costes.catalogo;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/**
 * Controlador REST (REST controller): traduce peticiones HTTP a llamadas al servicio.
 * Debe ser "delgado" (thin controller): sin lógica de negocio, solo HTTP <-> Java.
 *
 * @RestController = @Controller + @ResponseBody: lo que devuelven los métodos se
 * serializa a JSON automáticamente (con Jackson).
 * @RequestMapping fija el prefijo de URL común a todos los métodos.
 *
 * Fíjate en que no hay ningún try/catch: los errores los traduce a JSON
 * GlobalExceptionHandler (paquete comun), de forma centralizada.
 */
@RestController
@RequestMapping("/api/articulos")
public class ArticuloController {

    private final ArticuloService service;

    public ArticuloController(ArticuloService service) {
        this.service = service;
    }

    /** GET /api/articulos -> 200 OK con la lista (vacía [] si no hay ninguno). */
    @GetMapping
    public List<ArticuloResponse> listar() {
        return service.listar();
    }

    /**
     * GET /api/articulos/5 -> 200 OK con el articulo, o 404 si no existe.
     * @PathVariable toma el {id} de la URL y lo convierte a Integer
     * (si envían "abc", la conversión falla y respondemos 400).
     */
    @GetMapping("/{id}")
    public ArticuloResponse obtener(@PathVariable Integer id) {
        return service.obtener(id);
    }

    /**
     * POST /api/articulos -> 201 Created.
     *
     * @RequestBody: convierte el JSON del cuerpo en un ArticuloRequest.
     * @Valid: ejecuta las validaciones (@NotNull, @Positive...) antes de entrar al método.
     *
     * Convención REST: al crear se responde 201 (no 200) con la cabecera Location
     * apuntando a la URL del nuevo recurso, y el recurso creado en el cuerpo.
     */
    @PostMapping
    public ResponseEntity<ArticuloResponse> crear(@Valid @RequestBody ArticuloRequest request) {
        ArticuloResponse creado = service.crear(request);
        return ResponseEntity.created(URI.create("/api/articulos/" + creado.id())).body(creado);
    }

    @PutMapping("/{id}")
    public ArticuloResponse actualizar(@PathVariable Integer id, @Valid @RequestBody ArticuloRequest request) {
        return service.actualizar(id, request);
    }

    /** DELETE /{id} -> 204; 409 si el artículo tiene precios (hay que borrarlos antes). */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> borrar(@PathVariable Integer id) {
        service.borrar(id);
        return ResponseEntity.noContent().build();
    }
}
