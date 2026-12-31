package com.barcostes.bar_costes.demo;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.barcostes.bar_costes.lectura.LectorDocumentos;
import com.barcostes.bar_costes.lectura.LecturaIa;
import com.barcostes.bar_costes.lectura.LecturaIa.LineaIa;

/**
 * Adaptador del puerto LectorDocumentos para la demo: devuelve siempre la lectura del
 * ticket de ejemplo (demo/ticket-ejemplo.png), sin llamar a Claude. Así un visitante
 * anónimo no puede gastar saldo de la API. La validación y la revisión son las de verdad.
 */
@Component
@Profile("demo")
class LectorDocumentosDemo implements LectorDocumentos {

    private final Clock clock;

    LectorDocumentosDemo(Clock clock) {
        this.clock = clock;
    }

    @Override
    public LecturaIa leer(byte[] contenido, String tipoMime, String catalogo) {
        return new LecturaIa("Distribuciones Ejemplo", id(catalogo, "Distribuciones Ejemplo"),
                LocalDate.now(clock).toString(), List.of(
                new LineaIa("BARRIL CERVEZA 50L", "Barril", 1, 50, "L", 95.00, 21,
                        id(catalogo, "Cerveza de barril · Barril 1 x 50 L"), id(catalogo, "Cerveza de barril"),
                        "Cerveza de barril", "CERVEZAS", ""),
                new LineaIa("HUEVO L CARTON 30UD", "Cartón", 30, 1, "UNID", 5.90, 4,
                        id(catalogo, "Huevos · Cartón 30 x 1 UNID"), id(catalogo, "Huevos"),
                        "Huevos", "DESPENSA", ""),
                new LineaIa("ACEITE OLIVA GARRAFA 5L", "Garrafa", 1, 5, "L", 24.50, 4,
                        id(catalogo, "Aceite de oliva · Garrafa 1 x 5 L"), id(catalogo, "Aceite de oliva"),
                        "Aceite de oliva", "DESPENSA", ""),
                new LineaIa("GINEBRA EJEMPLO 70CL", "Botella", 1, 700, "ML", 9.80, 21,
                        -1, id(catalogo, "Ginebra"), "Ginebra", "LICORES", ""),
                // Sin tamaño, como en muchos tickets de verdad: obliga a la persona a completarlo.
                new LineaIa("VERMUT ROJO", "Botella", 1, 0, "", 6.40, 21,
                        -1, id(catalogo, "Vermut rojo"), "Vermut rojo", "LICORES",
                        "No aparece el tamaño de la botella")));
    }

    /** Busca en el texto del catálogo una línea "- 17: nombre" y devuelve 17, o -1 si no está. */
    static int id(String catalogo, String nombre) {
        return catalogo.lines()
                .filter(l -> l.matches("- \\d+: .*") && l.substring(l.indexOf(": ") + 2).equals(nombre))
                .map(l -> Integer.parseInt(l.substring(2, l.indexOf(": "))))
                .findFirst().orElse(-1);
    }
}
