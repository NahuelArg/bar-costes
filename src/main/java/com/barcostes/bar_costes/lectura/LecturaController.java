package com.barcostes.bar_costes.lectura;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import jakarta.validation.Valid;

/**
 *   POST /api/lecturas            (multipart/form-data, campo "archivo") -> 200 con lo leído, sin guardar
 *   POST /api/lecturas/confirmar  (JSON con lo revisado)                 -> 200 con el resumen de lo guardado
 *
 * multipart/form-data es el formato estándar para subir archivos desde un formulario
 * web; Spring lo convierte en un MultipartFile.
 */
@RestController
@RequestMapping("/api/lecturas")
public class LecturaController {

    private final LecturaService service;

    public LecturaController(LecturaService service) {
        this.service = service;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public LecturaResponse leer(@RequestParam("archivo") MultipartFile archivo) {
        return service.leer(archivo);
    }

    @PostMapping("/confirmar")
    public ConfirmarLecturaResponse confirmar(@Valid @RequestBody ConfirmarLecturaRequest request) {
        return service.confirmar(request);
    }
}
