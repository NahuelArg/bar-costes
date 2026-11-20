package com.barcostes.bar_costes.catalogo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;


@Service
public class ProveedorService {

    private final ProveedorRepository repository;

    public ProveedorService(ProveedorRepository repository){
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<ProveedorResponse> listar() {
        return repository.findAll().stream()
                .map(ProveedorResponse::from)
                .toList();
    }
}