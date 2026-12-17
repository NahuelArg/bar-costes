package com.barcostes.bar_costes.elaboracion;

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
 *   GET    /api/elaboraciones                                  listado
 *   POST   /api/elaboraciones                                  alta (201; 409 si el nombre existe)
 *   PUT    /api/elaboraciones/{id}                             cambiar nombre, IVA, precio, objetivo
 *   GET    /api/elaboraciones/{id}/escandallo                  cálculo completo
 *   POST   /api/elaboraciones/{id}/ingredientes                añadir ingrediente (409 si repetido)
 *   DELETE /api/elaboraciones/{id}/ingredientes/{idIngrediente} quitar ingrediente (204)
 */
@RestController
@RequestMapping("/api/elaboraciones")
public class ElaboracionController {

    private final ElaboracionService service;
    private final EscandalloService escandalloService;

    public ElaboracionController(ElaboracionService service, EscandalloService escandalloService) {
        this.service = service;
        this.escandalloService = escandalloService;
    }

    @GetMapping
    public List<ElaboracionResponse> listar() {
        return service.listar();
    }

    @PostMapping
    public ResponseEntity<ElaboracionResponse> crear(@Valid @RequestBody ElaboracionRequest request) {
        ElaboracionResponse creada = service.crear(request);
        return ResponseEntity.created(URI.create("/api/elaboraciones/" + creada.id())).body(creada);
    }

    @PutMapping("/{id}")
    public ElaboracionResponse actualizar(@PathVariable Integer id, @Valid @RequestBody ElaboracionRequest request) {
        return service.actualizar(id, request);
    }

    @GetMapping("/{id}/escandallo")
    public EscandalloResponse escandallo(@PathVariable Integer id) {
        return escandalloService.calcular(id);
    }

    @PostMapping("/{id}/ingredientes")
    public ResponseEntity<IngredienteResponse> anadirIngrediente(@PathVariable Integer id,
                                                                 @Valid @RequestBody IngredienteRequest request) {
        IngredienteResponse creado = service.anadirIngrediente(id, request);
        return ResponseEntity
                .created(URI.create("/api/elaboraciones/" + id + "/ingredientes/" + creado.id()))
                .body(creado);
    }

    @DeleteMapping("/{id}/ingredientes/{idIngrediente}")
    public ResponseEntity<Void> borrarIngrediente(@PathVariable Integer id, @PathVariable Integer idIngrediente) {
        service.borrarIngrediente(id, idIngrediente);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}")
    public ElaboracionResponse obtener(@PathVariable Integer id) {
        return service.obtener(id);
    }

    /** DELETE /{id} -> 204. Sus ingredientes se borran con ella (ON DELETE CASCADE en la BD). */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> borrar(@PathVariable Integer id) {
        service.borrar(id);
        return ResponseEntity.noContent().build();
    }
}
