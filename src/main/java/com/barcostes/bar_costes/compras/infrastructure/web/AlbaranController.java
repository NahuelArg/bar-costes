package com.barcostes.bar_costes.compras.infrastructure.web;

import java.io.IOException;
import java.net.URI;
import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.barcostes.bar_costes.lectura.ArchivoNoValidoException;
import com.barcostes.bar_costes.compras.application.AlbaranService;
import com.barcostes.bar_costes.compras.domain.model.Albaran.Cabecera;
import com.barcostes.bar_costes.compras.domain.model.EstadoAlbaran;
import com.barcostes.bar_costes.compras.domain.model.LineaAlbaran;

import jakarta.validation.Valid;

/**
 * Adaptador web (driving adapter) de compras:
 *   POST /api/albaranes                 multipart "archivo" -> 201, borrador leído por la IA
 *   GET  /api/albaranes?estado=...      -> lista (más recientes primero)
 *   GET  /api/albaranes/{id}
 *   PUT  /api/albaranes/{id}            -> corregir el borrador (exige "version")
 *   POST /api/albaranes/{id}/confirmar  -> CONFIRMADO + precios actualizados
 *   POST /api/albaranes/{id}/anular     -> ANULADO
 *
 * Confirmar y anular son POST a una "acción" y no un PUT del estado: no es editar un
 * campo, es un paso del proceso con sus propias reglas.
 */
@RestController
@RequestMapping("/api/albaranes")
public class AlbaranController {

    private final AlbaranService service;

    public AlbaranController(AlbaranService service) {
        this.service = service;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AlbaranResponse> subir(@RequestParam("archivo") MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw new ArchivoNoValidoException("No se ha recibido ningún archivo.");
        }
        byte[] contenido;
        try {
            contenido = archivo.getBytes();
        } catch (IOException e) {
            throw new ArchivoNoValidoException("No se ha podido leer el archivo subido.");
        }
        AlbaranResponse r = AlbaranResponse.from(service.subir(contenido, archivo.getContentType()));
        return ResponseEntity.created(URI.create("/api/albaranes/" + r.id())).body(r);
    }

    @GetMapping
    public List<AlbaranResponse> listar(@RequestParam(required = false) EstadoAlbaran estado) {
        return service.listar(estado).stream().map(AlbaranResponse::from).toList();
    }

    @GetMapping("/{id}")
    public AlbaranResponse obtener(@PathVariable int id) {
        return AlbaranResponse.from(service.obtener(id));
    }

    @PutMapping("/{id}")
    public AlbaranResponse corregir(@PathVariable int id, @Valid @RequestBody CorregirAlbaranRequest r) {
        Cabecera cabecera = new Cabecera(r.idProveedor(), r.numeroDocumento(), r.fecha(), r.totalDocumento());
        List<LineaAlbaran> lineas = r.lineas().stream()
                .map(l -> new LineaAlbaran(l.numeroLinea(), l.descripcionOriginal(), l.idArticulo(), l.cantidad(),
                        l.importe()))
                .toList();
        return AlbaranResponse.from(service.corregir(id, r.version(), cabecera, lineas));
    }

    @PostMapping("/{id}/confirmar")
    public AlbaranResponse confirmar(@PathVariable int id) {
        AlbaranService.Confirmacion c = service.confirmar(id);
        return AlbaranResponse.from(c.albaran(), c.preciosActualizados());
    }

    @PostMapping("/{id}/anular")
    public AlbaranResponse anular(@PathVariable int id) {
        return AlbaranResponse.from(service.anular(id));
    }
}
