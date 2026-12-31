package com.barcostes.bar_costes.compras.infrastructure.ia;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.barcostes.bar_costes.lectura.LecturaResponse;
import com.barcostes.bar_costes.lectura.LecturaResponse.LineaLeida;
import com.barcostes.bar_costes.lectura.LecturaService;
import com.barcostes.bar_costes.compras.domain.port.ExtractorReciboPort;

import tools.jackson.databind.json.JsonMapper;

/**
 * Adaptador del puerto ExtractorReciboPort que reutiliza la lectura con IA que ya existe
 * (LecturaService: valida el archivo, llama a Claude y descarta ids inventados).
 * Cuando se haga la tarea #8, el lector se moverá aquí y este adaptador desaparecerá;
 * el caso de uso no se entera porque depende del puerto.
 */
@Component
class ExtractorReciboLecturaAdapter implements ExtractorReciboPort {

    private final LecturaService lectura;
    private final JsonMapper json;

    ExtractorReciboLecturaAdapter(LecturaService lectura, JsonMapper json) {
        this.lectura = lectura;
        this.json = json;
    }

    @Override
    public ReciboExtraido extraer(byte[] contenido, String tipoMime) {
        LecturaResponse leido = lectura.leer(contenido, tipoMime);
        List<LineaExtraida> lineas = leido.lineas().stream()
                // La IA lee un precio por formato: la línea es 1 formato a ese importe.
                // La persona corrige la cantidad en la revisión si compró más de uno.
                .map(l -> new LineaExtraida(l.descripcion(), l.idArticulo(), BigDecimal.ONE, l.importeConIva(),
                        l.idArticulo() == null ? propuesta(l) : null))
                .toList();
        return new ReciboExtraido(leido.idProveedor(), leido.fecha(), lineas, json.writeValueAsString(leido));
    }

    /** Lo que la IA propone dar de alta cuando no reconoce el formato. */
    private String propuesta(LineaLeida l) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("idProducto", l.idProducto());
        p.put("nombreProducto", l.nombreProducto());
        p.put("categoria", l.categoria());
        p.put("envase", l.envase());
        p.put("unidadesPorFormato", l.unidadesPorFormato());
        p.put("contenidoPorUnidad", l.contenidoPorUnidad());
        p.put("unidadMedida", l.unidadMedida());
        p.put("idTipoIva", l.idTipoIva());
        p.put("dudas", l.dudas());
        return json.writeValueAsString(p);
    }
}
