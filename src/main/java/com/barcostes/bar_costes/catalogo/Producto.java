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

    // "De 1 kg salen 25": media de unidades por kilo, para productos que se compran al peso
    // y se gastan contando (tiras de pollo, croquetas). null = no se gasta por unidades. Ver V10.
    @Column(name = "unidades_por_kilo", precision = 12, scale = 4)
    private BigDecimal unidadesPorKilo;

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
                    + "; no se puede usar " + unidad + " (pasa a " + base + ")"
                    + pistaUnidadesPorKilo(base));
        }
    }

    /** Si el choque es kilos contra unidades y falta el dato, el mensaje dice cómo resolverlo. */
    private String pistaUnidadesPorKilo(UnidadMedida base){
        boolean kilosContraUnidades = (unidadBase == UnidadMedida.KG && base == UnidadMedida.UNID)
                || (unidadBase == UnidadMedida.UNID && base == UnidadMedida.KG);
        return kilosContraUnidades && unidadesPorKilo == null
                ? ". Si lo compras por kilo y lo gastas por unidades, indica cuántas unidades salen de 1 kg"
                : "";
    }

    /**
     * Unidad en la que se GASTA el producto (ración o ingrediente). Igual que adoptarUnidad,
     * salvo que un producto en KG admite UNID si se sabe cuántas salen de un kilo.
     * Los artículos (lo que se COMPRA) usan siempre adoptarUnidad: compras e inventario
     * necesitan sumar en una sola magnitud.
     */
    public void usarUnidad(UnidadMedida unidad, String campo){
        if (unidadesPorKilo != null && unidad == UnidadMedida.UNID) {
            return;
        }
        adoptarUnidad(unidad, campo);
    }

    /**
     * Apunta "de 1 kg salen N". El producto queda medido en KG.
     *
     * Si estaba en UNID solo porque una receta o ración se escribió antes que la primera
     * compra, pasa a KG: esas cantidades en unidades siguen valiendo con el dato nuevo.
     *
     * @param seCompra true si ya tiene artículos (entonces su unidad no se puede cambiar)
     */
    public void indicarUnidadesPorKilo(BigDecimal unidades, boolean seCompra){
        boolean pasableAKilos = unidadBase == null || unidadBase == UnidadMedida.KG
                || (unidadBase == UnidadMedida.UNID && !seCompra);
        if (!pasableAKilos) {
            throw new ReferenciaInvalidaException("unidadesPorKilo", "solo vale para productos que se compran por kilo; '"
                    + nombre + "' se mide en " + unidadBase);
        }
        unidadBase = UnidadMedida.KG;
        unidadesPorKilo = unidades;
    }

    /** El servicio comprueba antes que ninguna ración ni receta lo cuente por unidades. */
    public void quitarUnidadesPorKilo(){
        unidadesPorKilo = null;
    }

    public Optional<BigDecimal> getUnidadesPorKilo(){
        return Optional.ofNullable(unidadesPorKilo);
    }

    /**
     * Cuántas unidades base de GASTO hay en una unidad base de COMPRA; vacío si no se
     * pueden relacionar. Misma magnitud -> 1. Comprado en KG y gastado en UNID -> 25.
     *
     * Se pasa lo comprado a unidades (5 kg * 25 = 125, exacto) y no la ración a kilos
     * (1 / 7 = 0,142857..., periódico): así no se pierde una ración por redondeo.
     */
    public Optional<BigDecimal> factorDeGasto(UnidadMedida compra, UnidadMedida gasto){
        if (compra.unidadBase() == gasto.unidadBase()) {
            return Optional.of(BigDecimal.ONE);
        }
        return compra.unidadBase() == UnidadMedida.KG && gasto == UnidadMedida.UNID
                ? getUnidadesPorKilo()
                : Optional.empty();
    }

    /**
     * Deja la unidad base libre (null) si nada más la usa, para poder corregir un error
     * ("Harina" dada de alta en UNID cuando era KG) o empezar de cero al borrar el último uso.
     * La regla vive aquí; el servicio solo aporta el dato que la entidad no puede saber.
     *
     * @param otrosUsos artículos, raciones e ingredientes del producto SIN contar el que
     *                  se está editando (o, tras un borrado, todos los que quedan)
     *
     * Con "de 1 kg salen N" apuntado no se libera: ese dato ya dice que va en KG.
     */
    public void liberarUnidad(long otrosUsos){
        if (otrosUsos == 0 && unidadesPorKilo == null) {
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
