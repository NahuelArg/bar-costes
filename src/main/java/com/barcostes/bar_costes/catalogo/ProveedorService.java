package com.barcostes.bar_costes.catalogo;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProveedorService {

    private final ProveedorRepository repository;

    public ProveedorService(ProveedorRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<ProveedorResponse> listar() {
        return repository.findAll().stream()
                .map(ProveedorResponse::from)
                .toList();
    }

    @Transactional
    public ProveedorResponse crear(ProveedorRequest request) {
        // No hay referencias que comprobar: los datos ya vienen validados por @Valid.
        // save() hace el INSERT y devuelve la entidad con el id generado por la BD.
        Proveedor proveedor = repository.save(new Proveedor(request.nombre().trim(), request.tipo()));
        return ProveedorResponse.from(proveedor);
    }
}
