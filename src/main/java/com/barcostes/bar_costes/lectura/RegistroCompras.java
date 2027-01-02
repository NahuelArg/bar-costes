package com.barcostes.bar_costes.lectura;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Lo que lectura necesita de compras: guardar como compra confirmada lo que la persona revisó.
 *
 * La interfaz vive aquí y la implementa compras (inversión de dependencias, la D de SOLID):
 * compras ya depende de lectura para leer con IA, y al revés habría un ciclo entre módulos.
 */
public interface RegistroCompras {

    /** Se une a la transacción de quien llama: o se guarda todo, o nada. */
    void registrar(Compra compra);

    record Compra(int idProveedor, String numeroDocumento, LocalDate fecha, List<Linea> lineas) {
    }

    /** @param importe total de la línea (cantidad x precio de un formato), IVA incluido */
    record Linea(String descripcion, int idArticulo, BigDecimal cantidad, BigDecimal importe) {
    }
}
