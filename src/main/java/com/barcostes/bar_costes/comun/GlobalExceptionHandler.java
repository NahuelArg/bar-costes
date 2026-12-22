package com.barcostes.bar_costes.comun;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import tools.jackson.databind.exc.InvalidFormatException;
import tools.jackson.databind.exc.MismatchedInputException;

/**
 * Manejador global de excepciones (global exception handler).
 *
 * @RestControllerAdvice hace que esta clase "escuche" las excepciones que se escapan
 * de CUALQUIER controlador. Cada método @ExceptionHandler(X.class) se ejecuta cuando
 * se lanza una excepción de tipo X y decide qué respuesta HTTP se devuelve.
 *
 * Ventajas frente a poner try/catch en cada controlador:
 *  - Un único sitio para el formato de error: todos los endpoints responden igual.
 *  - Los servicios lanzan excepciones de negocio (ConflictoException...) sin saber
 *    nada de HTTP; aquí se traducen a códigos de estado (separación de responsabilidades).
 *  - Nada acaba en un 500 genérico con la traza (stack trace) del servidor.
 *
 * Formato: ProblemDetail, la implementación de Spring del estándar
 * "Problem Details for HTTP APIs" (RFC 9457, antes RFC 7807). Usar un estándar
 * permite que cualquier cliente sepa leer los errores sin documentación extra.
 *
 * Ejemplo de respuesta 400:
 * <pre>
 * {
 *   "type": "about:blank",
 *   "title": "Datos no válidos",
 *   "status": 400,
 *   "detail": "La petición contiene 2 errores de validación",
 *   "instance": "/api/articulos",
 *   "errores": [ { "campo": "formato", "mensaje": "es obligatorio" }, ... ]
 * }
 * </pre>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    public record ErrorCampo(String campo, String mensaje) {
    }

    // ---------- 400: errores del cliente ----------

    /** Falla alguna anotación de Bean Validation (@NotBlank, @Positive...) en un @Valid @RequestBody. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail validacion(MethodArgumentNotValidException ex) {
        List<ErrorCampo> errores = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> new ErrorCampo(fe.getField(), fe.getDefaultMessage()))
                .toList();
        ProblemDetail pd = problema(HttpStatus.BAD_REQUEST, "Datos no válidos",
                "La petición contiene " + errores.size() + " error(es) de validación");
        pd.setProperty("errores", errores);
        return pd;
    }

    /** JSON mal formado, o un valor que no se puede convertir (fecha, número o enum inválidos). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail jsonIlegible(HttpMessageNotReadableException ex) {
        ProblemDetail pd = problema(HttpStatus.BAD_REQUEST, "Cuerpo de la petición no válido",
                "El cuerpo no es un JSON válido o algún valor tiene un formato incorrecto");

        // Las excepciones se encadenan (exception chaining): Spring envuelve la de Jackson,
        // que a su vez puede envolver otra (p. ej. DateTimeParseException para una fecha).
        // Recorremos la cadena hasta encontrar la de Jackson, que sabe qué campo falló.
        MismatchedInputException jacksonEx = null;
        for (Throwable t = ex.getCause(); t != null && jacksonEx == null; t = t.getCause()) {
            if (t instanceof MismatchedInputException m) {
                jacksonEx = m;
            }
        }

        if (jacksonEx != null) {
            MismatchedInputException mie = jacksonEx;
            String campo = mie.getPath().stream()
                    .map(ref -> ref.getPropertyName() != null ? ref.getPropertyName() : "[" + ref.getIndex() + "]")
                    .collect(Collectors.joining("."));
            String mensaje = "tiene un formato incorrecto";
            if (mie instanceof InvalidFormatException ife) {
                Class<?> tipo = ife.getTargetType();
                mensaje = "valor '" + ife.getValue() + "' no válido";
                if (tipo != null && tipo.isEnum()) {
                    // Para un enum listamos los valores válidos: el cliente sabe cómo corregirlo.
                    mensaje += "; valores permitidos: " + Arrays.toString(tipo.getEnumConstants());
                } else if (tipo == java.time.LocalDate.class) {
                    mensaje += "; formato esperado AAAA-MM-DD (p. ej. 2026-12-01)";
                } else if (tipo != null) {
                    mensaje += "; se esperaba " + tipo.getSimpleName();
                }
            }
            pd.setProperty("errores", List.of(new ErrorCampo(campo, mensaje)));
        }
        return pd;
    }

    /** Parámetro de la URL con tipo incorrecto, p. ej. GET /api/articulos/abc. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail tipoParametro(MethodArgumentTypeMismatchException ex) {
        return problema(HttpStatus.BAD_REQUEST, "Parámetro no válido",
                "El parámetro '" + ex.getName() + "' tiene un valor no válido: " + ex.getValue());
    }

    /** El cuerpo referencia una entidad inexistente (idProducto, idProveedor...). */
    @ExceptionHandler(ReferenciaInvalidaException.class)
    public ProblemDetail referenciaInvalida(ReferenciaInvalidaException ex) {
        ProblemDetail pd = problema(HttpStatus.BAD_REQUEST, "Referencia no válida", ex.getMessage());
        pd.setProperty("errores", List.of(new ErrorCampo(ex.getCampo(), ex.getMessage())));
        return pd;
    }

    // ---------- 404 / 409 ----------

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ProblemDetail noEncontrado(RecursoNoEncontradoException ex) {
        return problema(HttpStatus.NOT_FOUND, "Recurso no encontrado", ex.getMessage());
    }

    @ExceptionHandler(ConflictoException.class)
    public ProblemDetail conflicto(ConflictoException ex) {
        return problema(HttpStatus.CONFLICT, "Conflicto", ex.getMessage());
    }

    /** Se rompe una regla del dominio, p. ej. confirmar un albarán ya confirmado. */
    @ExceptionHandler(com.barcostes.bar_costes.shared.domain.ReglaDeNegocioException.class)
    public ProblemDetail reglaDeNegocio(com.barcostes.bar_costes.shared.domain.ReglaDeNegocioException ex) {
        return problema(HttpStatus.CONFLICT, "Operación no permitida", ex.getMessage());
    }

    /** Falta algo para confirmar el albarán: 422 con TODOS los problemas, para enseñarlos de una vez. */
    @ExceptionHandler(com.barcostes.bar_costes.compras.domain.model.AlbaranIncompletoException.class)
    public ProblemDetail albaranIncompleto(com.barcostes.bar_costes.compras.domain.model.AlbaranIncompletoException ex) {
        ProblemDetail pd = problema(HttpStatus.UNPROCESSABLE_CONTENT, "Albarán incompleto", ex.getMessage());
        pd.setProperty("problemas", ex.getProblemas());
        return pd;
    }

    /**
     * Optimistic locking: otra pantalla (u otra petición a la vez) guardó antes.
     * Lo lanza el caso de uso al comparar versiones, o Hibernate si el UPDATE
     * "... AND version = ?" no encuentra la fila.
     */
    @ExceptionHandler({com.barcostes.bar_costes.compras.application.AlbaranModificadoException.class,
            org.springframework.orm.ObjectOptimisticLockingFailureException.class})
    public ProblemDetail concurrencia(RuntimeException ex) {
        return problema(HttpStatus.CONFLICT, "Modificado por otra pantalla",
                "Este registro ha cambiado desde que lo abriste. Recárgalo para ver la última versión.");
    }

    /**
     * Red de seguridad: si una restricción de la base de datos salta igualmente
     * (p. ej. dos peticiones simultáneas pasan la comprobación previa de duplicado),
     * respondemos 409 en lugar de 500. No exponemos el mensaje SQL al cliente.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail integridad(DataIntegrityViolationException ex) {
        log.warn("Violación de integridad de datos: {}", ex.getMostSpecificCause().getMessage());
        return problema(HttpStatus.CONFLICT, "Conflicto",
                "La operación entra en conflicto con datos existentes (registro duplicado o referencia no válida)");
    }

    // ---------- Lectura de documentos con IA ----------

    @ExceptionHandler(com.barcostes.bar_costes.lectura.ArchivoNoValidoException.class)
    public ProblemDetail archivoNoValido(com.barcostes.bar_costes.lectura.ArchivoNoValidoException ex) {
        return problema(HttpStatus.BAD_REQUEST, "Archivo no válido", ex.getMessage());
    }

    /** El archivo supera spring.servlet.multipart.max-file-size: 413 Content Too Large. */
    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ProblemDetail archivoGrande(org.springframework.web.multipart.MaxUploadSizeExceededException ex) {
        return problema(HttpStatus.PAYLOAD_TOO_LARGE, "Archivo demasiado grande",
                "El archivo es demasiado grande. Prueba con una foto más pequeña o un PDF de menos páginas.");
    }

    @ExceptionHandler(com.barcostes.bar_costes.lectura.LecturaFallidaException.class)
    public ProblemDetail lecturaFallida(com.barcostes.bar_costes.lectura.LecturaFallidaException ex) {
        return problema(HttpStatus.UNPROCESSABLE_CONTENT, "No se ha podido leer", ex.getMessage());
    }

    @ExceptionHandler(ServicioNoDisponibleException.class)
    public ProblemDetail servicioNoDisponible(ServicioNoDisponibleException ex) {
        return problema(HttpStatus.SERVICE_UNAVAILABLE, "Servicio no disponible", ex.getMessage());
    }

    private static ProblemDetail problema(HttpStatus status, String titulo, String detalle) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detalle);
        pd.setTitle(titulo);
        return pd;
    }
}
