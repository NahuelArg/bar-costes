package com.barcostes.bar_costes.lectura;

import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaBase64ImageSource;
import com.anthropic.models.beta.messages.BetaBase64PdfSource;
import com.anthropic.models.beta.messages.BetaContentBlockParam;
import com.anthropic.models.beta.messages.BetaJsonOutputFormat;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.BetaTextBlockParam;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.barcostes.bar_costes.comun.ServicioNoDisponibleException;

import tools.jackson.databind.json.JsonMapper;

/**
 * "Adaptador" (adapter) que implementa LectorDocumentos con la API de Claude.
 *
 * Es la ÚNICA clase que sabe que detrás hay Claude: el resto del código solo conoce
 * la interfaz. Usa el SDK oficial de Anthropic para Java (com.anthropic:anthropic-java).
 *
 * Decisiones:
 *  - Modelo configurable (app.ia.modelo), por defecto claude-opus-5-5: el más fiable
 *    leyendo fotos torcidas o con poca luz. Se puede bajar a otro más barato sin tocar código.
 *  - Salida estructurada con esquema JSON (EsquemaLectura): la respuesta siempre tiene
 *    la forma esperada.
 *  - "fallbacks": si el modelo rechazara la petición (caso muy raro con facturas), la
 *    API reintenta sola con un modelo de respaldo. Necesita el endpoint beta.
 *  - La clave de API se lee de la variable de entorno ANTHROPIC_API_KEY, nunca del código.
 */
@Component
public class ClaudeLectorDocumentos implements LectorDocumentos {

    private static final Logger log = LoggerFactory.getLogger(ClaudeLectorDocumentos.class);

    /**
     * Instrucciones de sistema (system prompt). Están escritas a partir de documentos
     * reales del bar (Makro, Kodeka, Euskal Exclusivas): describen qué buscar y las
     * trampas habituales (precios sin IVA, productos al peso, tamaño en la descripción).
     */
    static final String INSTRUCCIONES = """
            Lees albaranes, facturas y tickets de proveedores de un bar en España y extraes
            los productos comprados para apuntar sus precios y cuánto se ha comprado.

            Qué extraer:
            - Solo líneas de producto. Ignora portes, recargos, líneas a 0 € y textos legales.
            - Ignora los datos del cliente (nombre, NIF, dirección, cuenta bancaria): no los copies.
            - El proveedor es quien emite el documento, no el bar.

            Precios:
            - precioUnitarioSinIva es el precio de UN formato sin IVA. En estos documentos el
              precio unitario suele ser neto (sin IVA) y el IVA aparece por línea o en el resumen
              (4 %, 10 % o 21 %). Si solo aparece el precio con IVA, quítaselo.
            - Si hay descuento en la línea, usa el precio ya descontado.
            - Si el IVA solo está en el resumen, deduce el de cada línea (alimentación 10 % o 4 %,
              bebidas alcohólicas y desechables 21 %).

            Cantidad:
            - cantidad es cuántos formatos se han comprado: "3 CAJAS MAHOU 24X33" es cantidad 3 de un
              formato de 24 unidades. No la confundas con las unidades que trae cada formato.
            - Tiene que cuadrar: cantidad x precio del formato = importe de la línea. Si el documento
              da el precio por unidad suelta pero se compra en cajas, ajusta formato, precio y cantidad
              para que cuadre.
            - Si no se lee, pon 0 y explícalo en dudas. No la inventes.

            Formato:
            - Productos al peso (cantidad con decimales y precio por kilo, p. ej. "3,556 · 1 KILO ·
              7,94 €"): envase "Kilo", unidadesPorFormato 1, contenidoPorUnidad 1, unidadMedida KG
              y el precio por kilo. La cantidad son los kilos comprados (3.556).
            - El tamaño suele ir en la descripción: "70CL" son 700 ML, "1,85KG" son 1,85 KG,
              "2550G" son 2550 G, "10 LITROS" son 10 L, "TARRO 18 PINTXO" son 18 UNID de 1,
              "25U" o "100UD" son unidades, "BOBINA 106MT (6UND)" son 6 unidades de 106 M.
            - Si no aparece el tamaño (p. ej. "MARTINI ROJO"), pon contenidoPorUnidad 0,
              unidadMedida "" y explícalo en dudas. No lo inventes.

            Categoría: asigna a cada producto su familia (LICORES para ginebra, vermut, cremas de
            licor...; DESPENSA para conservas, salsas y aceites; DESECHABLES para envases y guantes).

            Catálogo:
            - Te paso los proveedores, productos y formatos que ya existen. Usa sus ids solo si
              es claramente lo mismo (mismo producto y, para el formato, mismo tamaño). Ante la
              duda, -1: es mejor crear uno nuevo que asignar mal un precio.
            """;

    private final String apiKey;
    private final String modelo;
    private final JsonMapper jsonMapper;
    private volatile AnthropicClient cliente; // se crea al primer uso (lazy)

    public ClaudeLectorDocumentos(@Value("${app.ia.api-key:}") String apiKey,
                                  @Value("${app.ia.modelo:claude-opus-5-5}") String modelo,
                                  JsonMapper jsonMapper) {
        this.apiKey = apiKey;
        this.modelo = modelo;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public LecturaIa leer(byte[] contenido, String tipoMime, String catalogo) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ServicioNoDisponibleException(
                    "La lectura de tickets no está configurada: falta la clave de la API (ANTHROPIC_API_KEY).");
        }

        MessageCreateParams params = MessageCreateParams.builder()
                .model(modelo)
                .maxTokens(16000L)
                .system(INSTRUCCIONES)
                // Effort "medium" (el valor por defecto de este modelo, puesto explícito):
                // leer una factura no necesita razonamiento profundo.
                .outputConfig(BetaOutputConfig.builder()
                        .effort(BetaOutputConfig.Effort.MEDIUM)
                        .format(BetaJsonOutputFormat.builder()
                                .schema(esquema())
                                .build())
                        .build())
                // Modelo de respaldo gestionado por la API si este rechaza la petición.
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .fallbacksDefault()
                .addUserMessageOfContentBlockParams(List.of(
                        bloqueArchivo(contenido, tipoMime),
                        BetaContentBlockParam.ofText(BetaTextBlockParam.builder()
                                .text("Catálogo existente:\n" + catalogo
                                        + "\n\nExtrae los productos de este documento.")
                                .build())))
                .build();

        BetaMessage respuesta;
        try {
            respuesta = cliente().beta().messages().create(params);
        } catch (AnthropicException e) {
            // El detalle técnico va al log; al usuario, un mensaje que diga QUÉ HACER.
            log.warn("Error llamando a la API de Claude: {}", e.getMessage());
            throw new ServicioNoDisponibleException(mensajeParaUsuario(e));
        }

        // Comprobar SIEMPRE por qué terminó la respuesta antes de leer el contenido.
        BetaStopReason motivo = respuesta.stopReason().orElse(null);
        if (BetaStopReason.REFUSAL.equals(motivo) || BetaStopReason.MAX_TOKENS.equals(motivo)) {
            log.warn("Lectura no completada: stop_reason={}", motivo);
            throw new LecturaFallidaException(
                    "No se ha podido leer el documento. Prueba con una foto más nítida o apunta los precios a mano.");
        }

        String json = respuesta.content().stream()
                .flatMap(bloque -> bloque.text().stream())
                .map(t -> t.text())
                .collect(Collectors.joining());
        log.info("Documento leído con {}: {} tokens de entrada, {} de salida",
                modelo, respuesta.usage().inputTokens(), respuesta.usage().outputTokens());
        return jsonMapper.readValue(json, LecturaIa.class);
    }

    /**
     * Traduce un error de la API a un mensaje útil. No es lo mismo "sin saldo" (reintentar
     * no sirve: hay que pagar) que "servicio saturado" (reintentar en un rato sí sirve).
     *
     * AnthropicServiceException = la API respondió con un código de error HTTP.
     * Cualquier otra AnthropicException (AnthropicIoException...) = no hubo respuesta: red o timeout.
     */
    static String mensajeParaUsuario(AnthropicException e) {
        if (e instanceof AnthropicServiceException s) {
            return mensajePorEstado(s.statusCode(), String.valueOf(s.getMessage()));
        }
        return "No hay conexión con el servicio de lectura. Comprueba internet e inténtalo de nuevo.";
    }

    /** Función pura (fácil de probar): código HTTP + texto del error -> mensaje para el usuario. */
    static String mensajePorEstado(int estado, String detalle) {
        // La falta de saldo llega como 400 "invalid_request_error", sin un tipo propio: no hay
        // más remedio que mirar el texto. Si algún día cambia la frase, caerá en el mensaje genérico.
        if (estado == 402 || detalle.toLowerCase().contains("credit balance")) {
            return "La cuenta de la API de Claude no tiene saldo. Añade créditos en console.anthropic.com "
                    + "(Settings → Billing) y vuelve a intentarlo.";
        }
        return switch (estado) {
            case 401 -> "La clave de la API no es válida. Revisa la variable ANTHROPIC_API_KEY.";
            case 403 -> "La clave de la API no tiene permiso para este modelo. Revisa la cuenta en console.anthropic.com.";
            case 413 -> "El archivo es demasiado grande para leerlo. Prueba con una foto más pequeña o menos páginas.";
            case 429 -> "Demasiadas lecturas seguidas. Espera un minuto y vuelve a intentarlo.";
            case 500, 502, 503, 504, 529 -> "El servicio de lectura está saturado o caído ahora mismo. Inténtalo en unos minutos.";
            default -> "El servicio de lectura ha devuelto un error (código " + estado + "). Inténtalo de nuevo o "
                    + "apunta los precios a mano.";
        };
    }

    /** Imagen o PDF codificado en Base64 (texto), que es como viaja dentro del JSON de la petición. */
    private static BetaContentBlockParam bloqueArchivo(byte[] contenido, String tipoMime) {
        String base64 = Base64.getEncoder().encodeToString(contenido);
        if ("application/pdf".equals(tipoMime)) {
            return BetaContentBlockParam.ofDocument(BetaBase64PdfSource.builder().data(base64).build());
        }
        return BetaContentBlockParam.ofImage(BetaBase64ImageSource.builder()
                .data(base64)
                .mediaType(BetaBase64ImageSource.MediaType.of(tipoMime))
                .build());
    }

    private static BetaJsonOutputFormat.Schema esquema() {
        BetaJsonOutputFormat.Schema.Builder b = BetaJsonOutputFormat.Schema.builder();
        EsquemaLectura.LECTURA.forEach((clave, valor) -> b.putAdditionalProperty(clave, JsonValue.from(valor)));
        return b.build();
    }

    /** Cliente creado una sola vez y reutilizado (mantiene las conexiones HTTP abiertas). */
    private AnthropicClient cliente() {
        if (cliente == null) {
            synchronized (this) {
                if (cliente == null) {
                    cliente = AnthropicOkHttpClient.builder().apiKey(apiKey).build();
                }
            }
        }
        return cliente;
    }
}
