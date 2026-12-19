package com.barcostes.bar_costes.catalogo;

import java.math.BigDecimal;
import java.util.Optional;

import com.barcostes.bar_costes.comun.ReferenciaInvalidaException;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "producto")
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_producto")
    private Integer id;

    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_tipo_iva", nullable = false)
    private TipoIva tipoIva;

    // Merma estimada en % (0 a <100). Ver V3__raciones_y_merma.sql.
    // Se inicializa a 0 en Java igual que el DEFAULT de la BD, para que un producto
    // recién creado con "new" tenga el mismo valor que tendría leído de la base de datos.
    @Column(name = "merma_porcentaje", nullable = false, precision = 12, scale = 4)
    private BigDecimal mermaPorcentaje = BigDecimal.ZERO;

    // Familia del producto para agrupar listas. EnumType.STRING: se guarda el nombre ("LICORES").
    @Enumerated(EnumType.STRING)
    @Column(name = "categoria", nullable = false, length = 30)
    private CategoriaProducto categoria = CategoriaProducto.OTROS;

    // Unidad en la que se cuenta y se compra el producto: KG, L, UNID o M (ver V6 y V8).
    // null = todavía no tiene artículos, raciones ni ingredientes; la fija el primero.
    @Enumerated(EnumType.STRING)
    @Column(name = "unidad_base", length = 4)
    private UnidadMedida unidadBase;

    protected Producto(){}

    public Producto(String nombre, TipoIva tipoIva){
        this(nombre, tipoIva, CategoriaProducto.OTROS);
    }

    public Producto(String nombre, TipoIva tipoIva, CategoriaProducto categoria){
        this.nombre = nombre;
        this.tipoIva = tipoIva;
        this.categoria = categoria == null ? CategoriaProducto.OTROS : categoria;
    }

    public Integer getId(){
        return id;
    }

    public String getNombre(){
        return nombre;
    }

    public TipoIva getTipoIva(){
        return tipoIva;
    }

    /** Cambia los datos editables (la merma tiene su propio método y endpoint). */
    public void actualizar(String nombre, TipoIva tipoIva, CategoriaProducto categoria){
        this.nombre = nombre;
        this.tipoIva = tipoIva;
        this.categoria = categoria == null ? CategoriaProducto.OTROS : categoria;
    }

    public CategoriaProducto getCategoria(){
        return categoria;
    }

    /** KG, L, UNID o M; vacío si el producto aún no se ha usado en ningún artículo, ración o receta. */
    public Optional<UnidadMedida> getUnidadBase(){
        return Optional.ofNullable(unidadBase);
    }

    /**
     * Invariante (regla que la entidad garantiza siempre): un producto se mide en UNA sola
     * magnitud. Si la cerveza se compra en L, no puede tener un artículo en KG.
     *
     * Lo llaman todos los sitios que asocian una unidad al producto (artículo, ración,
     * ingrediente, lectura de tickets). Si el producto aún no tiene unidad base, la adopta.
     * G y ML son compatibles con KG y L: 330 ML de cerveza sigue siendo L.
     *
     * @param campo ruta del campo para el mensaje de error 400 (p. ej. "unidadMedida")
     */
    public void adoptarUnidad(UnidadMedida unidad, String campo){
        UnidadMedida base = unidad.unidadBase();
        if (unidadBase == null) {
            unidadBase = base;
        } else if (unidadBase != base) {
            throw new ReferenciaInvalidaException(campo, "'" + nombre + "' se mide en " + unidadBase
                    + "; no se puede usar " + unidad + " (pasa a " + base + ")");
        }
    }

    /**
     * Deja la unidad base libre (null) si nada más la usa, para poder corregir un error
     * ("Harina" dada de alta en UNID cuando era KG) o empezar de cero al borrar el último uso.
     * La regla vive aquí; el servicio solo aporta el dato que la entidad no puede saber.
     *
     * @param otrosUsos artículos, raciones e ingredientes del producto SIN contar el que
     *                  se está editando (o, tras un borrado, todos los que quedan)
     */
    public void liberarUnidad(long otrosUsos){
        if (otrosUsos == 0) {
            unidadBase = null;
        }
    }

    public BigDecimal getMermaPorcentaje(){
        return mermaPorcentaje;
    }

    /**
     * Método de negocio en lugar de un setter genérico: el nombre dice QUÉ cambia
     * y es el único punto por el que se modifica la merma (encapsulación).
     * La validación del rango la hacen el DTO (@DecimalMin/@DecimalMax) y el CHECK de la BD.
     */
    public void cambiarMerma(BigDecimal nuevaMerma){
        this.mermaPorcentaje = nuevaMerma;
    }

}
