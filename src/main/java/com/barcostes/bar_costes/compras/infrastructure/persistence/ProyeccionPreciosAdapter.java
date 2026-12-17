package com.barcostes.bar_costes.compras.infrastructure.persistence;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.barcostes.bar_costes.catalogo.Articulo;
import com.barcostes.bar_costes.catalogo.ArticuloRepository;
import com.barcostes.bar_costes.catalogo.Precio;
import com.barcostes.bar_costes.catalogo.PrecioRepository;
import com.barcostes.bar_costes.catalogo.Proveedor;
import com.barcostes.bar_costes.catalogo.ProveedorRepository;
import com.barcostes.bar_costes.compras.domain.model.Albaran;
import com.barcostes.bar_costes.compras.domain.model.EstadoAlbaran;
import com.barcostes.bar_costes.compras.domain.port.ProyeccionPreciosPort;

/**
 * Escribe en la tabla precio lo pagado en un albarán confirmado.
 *
 * Upsert (insertar o actualizar) por (artículo, proveedor, fecha), que es la clave única de
 * precio: si ese día ya había un precio para ese formato, se actualiza en lugar de duplicarlo.
 */
@Component
class ProyeccionPreciosAdapter implements ProyeccionPreciosPort {

    private final AlbaranLineaJpaRepository lineas;
    private final PrecioRepository precios;
    private final ArticuloRepository articulos;
    private final ProveedorRepository proveedores;

    ProyeccionPreciosAdapter(AlbaranLineaJpaRepository lineas, PrecioRepository precios,
                             ArticuloRepository articulos, ProveedorRepository proveedores) {
        this.lineas = lineas;
        this.precios = precios;
        this.articulos = articulos;
        this.proveedores = proveedores;
    }

    @Override
    public int proyectar(Albaran albaran) {
        if (albaran.getEstado() != EstadoAlbaran.CONFIRMADO) {
            throw new IllegalStateException("Solo se proyectan albaranes confirmados");
        }
        int idAlbaran = albaran.getId().orElseThrow();
        Proveedor proveedor = proveedores.getReferenceById(albaran.getCabecera().idProveedor());
        var fecha = albaran.getCabecera().fecha();

        /*
         * Si el mismo formato aparece en dos líneas (2 cajas + 1 caja de la misma cerveza),
         * el precio es la MEDIA PONDERADA: total pagado / total de formatos. Guardar cada
         * línea por separado haría que la segunda pisara a la primera.
         * LinkedHashMap: conserva el orden, así el precio se vincula a la primera línea.
         */
        Map<Integer, List<AlbaranLineaJpaEntity>> porArticulo = lineas.findByAlbaranIdOrderByNumeroLineaAsc(idAlbaran)
                .stream()
                .collect(Collectors.groupingBy(l -> l.idArticulo, LinkedHashMap::new, Collectors.toList()));

        porArticulo.forEach((idArticulo, grupo) -> {
            BigDecimal importe = grupo.stream().map(l -> l.importe).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal cantidad = grupo.stream().map(l -> l.cantidad).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal porFormato = importe.divide(cantidad, 4, RoundingMode.HALF_UP);
            Articulo articulo = articulos.getReferenceById(idArticulo);

            Precio precio = precios.findByArticuloIdAndProveedorIdAndFecha(idArticulo, proveedor.getId(), fecha)
                    .orElseGet(() -> precios.save(new Precio(articulo, proveedor, fecha, porFormato)));
            precio.actualizar(articulo, proveedor, fecha, porFormato);
            precio.vincularALineaAlbaran(grupo.getFirst().id);
        });
        return porArticulo.size();
    }
}
