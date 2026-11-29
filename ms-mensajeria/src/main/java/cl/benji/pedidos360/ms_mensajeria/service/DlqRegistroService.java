package cl.benji.pedidos360.ms_mensajeria.service;

import cl.benji.pedidos360.ms_mensajeria.dto.MensajeFallidoDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

/**
 * Registra en el log los mensajes no entregados que llegan a las DLQ y
 * conserva los ultimos en memoria para consultarlos por /admin/rabbitmq/dlq.
 * El log es el registro durable (journald en la EC2); la lista en memoria es
 * solo una vista rapida y se pierde al reiniciar el servicio.
 */
@Service
@Slf4j
public class DlqRegistroService {

    static final int MAX_REGISTROS = 50;
    static final int MAX_PAYLOAD = 500;

    private final Deque<MensajeFallidoDTO> ultimos = new ArrayDeque<>();

    public MensajeFallidoDTO registrar(Message message) {
        MessageProperties props = message.getMessageProperties();
        Map<String, ?> muerte = primeraMuerte(props);

        MensajeFallidoDTO registro = new MensajeFallidoDTO(
                props.getConsumerQueue(),
                texto(muerte, "queue"),
                texto(muerte, "exchange"),
                routingKeyOriginal(muerte),
                texto(muerte, "reason"),
                numero(muerte, "count"),
                payload(message.getBody()),
                Instant.now());

        log.warn("DLQ {} <- mensaje no entregado: colaOrigen={} exchange={} routingKey={} motivo={} intentos={} payload={}",
                registro.dlq(), registro.colaOrigen(), registro.exchangeOrigen(), registro.routingKey(),
                registro.motivo(), registro.intentos(), registro.payload());

        synchronized (ultimos) {
            ultimos.addFirst(registro);
            while (ultimos.size() > MAX_REGISTROS) {
                ultimos.removeLast();
            }
        }
        return registro;
    }

    /** Ultimos mensajes registrados, del mas reciente al mas antiguo. */
    public List<MensajeFallidoDTO> ultimos() {
        synchronized (ultimos) {
            return new ArrayList<>(ultimos);
        }
    }

    /** RabbitMQ deja primero la muerte mas reciente en x-death. */
    private static Map<String, ?> primeraMuerte(MessageProperties props) {
        List<Map<String, ?>> xDeath = props.getXDeathHeader();
        return (xDeath == null || xDeath.isEmpty()) ? Map.of() : xDeath.get(0);
    }

    private static String texto(Map<String, ?> mapa, String clave) {
        Object valor = mapa.get(clave);
        return valor == null ? "desconocido" : valor.toString();
    }

    private static long numero(Map<String, ?> mapa, String clave) {
        return mapa.get(clave) instanceof Number n ? n.longValue() : 0L;
    }

    private static String routingKeyOriginal(Map<String, ?> muerte) {
        if (muerte.get("routing-keys") instanceof List<?> claves && !claves.isEmpty()) {
            return claves.get(0).toString();
        }
        return "desconocido";
    }

    private static String payload(byte[] cuerpo) {
        if (cuerpo == null) {
            return "";
        }
        String texto = new String(cuerpo, StandardCharsets.UTF_8);
        return texto.length() > MAX_PAYLOAD ? texto.substring(0, MAX_PAYLOAD) + "..." : texto;
    }
}
