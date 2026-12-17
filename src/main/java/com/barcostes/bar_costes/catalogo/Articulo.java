package com.barcostes.bar_costes.catalogo;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Presentación concreta de un producto tal como se compra.
 *
 * Ejemplo: Producto "Cerveza" -> Articulo "Caja" con 24 unidades de 330 ML.
 * Un mismo producto puede tener varios articulos (botellín, barril, caja...).
 *
 * @Entity indica a JPA/Hibernate (ORM, Object-Relational Mapping) que esta clase
 * se corresponde con una tabla. Como en application.properties tenemos
 * ddl-auto=validate, Hibernate NO crea la tabla: solo comprueba al arrancar que
 * coincide con la que creó Flyway. Si algo no cuadra, la aplicación no arranca.
 */
@Entity
@Table(name = "articulo")
public class Articulo {

    // Clave primaria. IDENTITY = la genera la base de datos (columna SERIAL en PostgreSQL).
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_articulo")
    private Integer id;

    // Relación muchos-a-uno (many-to-one): muchos articulos pertenecen a un producto.
    // En la tabla es la clave foránea (foreign key) id_producto.
    // LAZY (carga perezosa): el Producto no se lee de la BD hasta que se usa.
    //   Es la buena práctica por defecto; cuando sí lo necesitamos lo pedimos
    //   explícitamente con @EntityGraph en el repositorio (ver ArticuloRepository).
    // optional = false: un articulo siempre tiene producto (coincide con NOT NULL).
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_producto", nullable = false)
    private Producto producto;

    // Texto que describe el envase: "Caja", "Barril", "Botella"...
    @Column(name = "formato", nullable = false, length = 30)
    private String formato;

    // Cuántas unidades trae el formato (24 botellines en una caja).
    @Column(name = "unidades_por_formato", nullable = false)
    private Integer unidadesPorFormato;

    // Contenido de cada unidad (330 en el ejemplo). BigDecimal y no double:
    // double tiene errores de redondeo binario (0.1 + 0.2 != 0.3), inaceptable
    // para cálculos de costes. precision/scale reflejan NUMERIC(12,4) (V6).
    @Column(name = "contenido_por_unidad", nullable = false, precision = 12, scale = 4)
    private BigDecimal contenidoPorUnidad;

    // EnumType.STRING guarda el nombre ("ML"). Nunca uses ORDINAL (guarda 0,1,2...):
    // si reordenas el enum, los datos antiguos pasan a significar otra cosa.
    @Enumerated(EnumType.STRING)
    @Column(name = "unidad_medida", nullable = false, length = 10)
    private UnidadMedida unidadMedida;

    // JPA necesita un constructor sin argumentos para crear la instancia al leer de la BD.
    // Lo hacemos protected para que el resto del código no cree articulos "vacíos".
    protected Articulo() {
    }

    // Constructor de negocio: obliga a pasar todos los datos necesarios.
    // El id no se pasa porque lo asigna la base de datos al insertar.
    public Articulo(Producto producto, String formato, Integer unidadesPorFormato,
                    BigDecimal contenidoPorUnidad, UnidadMedida unidadMedida) {
        this.producto = producto;
        this.formato = formato;
        this.unidadesPorFormato = unidadesPorFormato;
        this.contenidoPorUnidad = contenidoPorUnidad;
        this.unidadMedida = unidadMedida;
    }

    /**
     * Métodos de negocio en lugar de setters sueltos: se cambia todo a la vez y en un
     * único sitio, así la entidad nunca queda "a medias".
     */
    public void actualizar(Producto producto, String formato, Integer unidadesPorFormato,
                           BigDecimal contenidoPorUnidad, UnidadMedida unidadMedida) {
        this.producto = producto;
        this.formato = formato;
        this.unidadesPorFormato = unidadesPorFormato;
        this.contenidoPorUnidad = contenidoPorUnidad;
        this.unidadMedida = unidadMedida;
    }

    // Solo getters (sin setters): la entidad no se modifica desde fuera de forma arbitraria.
    public Integer getId() { return id; }
    public Producto getProducto() { return producto; }
    public String getFormato() { return formato; }
    public Integer getUnidadesPorFormato() { return unidadesPorFormato; }
    public BigDecimal getContenidoPorUnidad() { return contenidoPorUnidad; }
    public UnidadMedida getUnidadMedida() { return unidadMedida; }
}
