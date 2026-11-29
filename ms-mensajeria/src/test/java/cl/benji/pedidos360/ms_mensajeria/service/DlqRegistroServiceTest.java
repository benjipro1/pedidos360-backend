package cl.benji.pedidos360.ms_mensajeria.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import cl.benji.pedidos360.ms_mensajeria.dto.MensajeFallidoDTO;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

class DlqRegistroServiceTest {

    private final DlqRegistroService servicio = new DlqRegistroService();

    @Test
    void registraOrigenYMotivoDesdeLaCabeceraXDeath() {
        Message mensaje = mensajeEnDlq("notificaciones.dlq",
                "{\"pedidoId\":7,\"usuarioEmail\":\"\"}",
                Map.of("queue", "notificaciones.queue",
                        "exchange", "pedidos.direct.exchange",
                        "routing-keys", List.of("pedido.creado"),
                        "reason", "rejected",
                        "count", 1L));

        MensajeFallidoDTO registro = servicio.registrar(mensaje);

        assertThat(registro.dlq()).isEqualTo("notificaciones.dlq");
        assertThat(registro.colaOrigen()).isEqualTo("notificaciones.queue");
        assertThat(registro.exchangeOrigen()).isEqualTo("pedidos.direct.exchange");
        assertThat(registro.routingKey()).isEqualTo("pedido.creado");
        assertThat(registro.motivo()).isEqualTo("rejected");
        assertThat(registro.intentos()).isEqualTo(1L);
        assertThat(registro.payload()).contains("\"pedidoId\":7");
        assertThat(servicio.ultimos()).containsExactly(registro);
    }

    @Test
    void sinCabeceraXDeathRegistraIgualConValoresPorDefecto() {
        MensajeFallidoDTO registro = servicio.registrar(mensajeEnDlq("auditoria.dlq", "no es json", null));

        assertThat(registro.colaOrigen()).isEqualTo("desconocido");
        assertThat(registro.motivo()).isEqualTo("desconocido");
        assertThat(registro.intentos()).isZero();
        assertThat(registro.payload()).isEqualTo("no es json");
    }

    @Test
    void recortaPayloadLargoYConservaSoloLosUltimosRegistros() {
        for (int i = 0; i < DlqRegistroService.MAX_REGISTROS + 5; i++) {
            servicio.registrar(mensajeEnDlq("documentos.dlq", "m" + i, null));
        }
        servicio.registrar(mensajeEnDlq("documentos.dlq", "x".repeat(DlqRegistroService.MAX_PAYLOAD + 100), null));

        List<MensajeFallidoDTO> ultimos = servicio.ultimos();
        assertThat(ultimos).hasSize(DlqRegistroService.MAX_REGISTROS);
        assertThat(ultimos.get(0).payload()).hasSize(DlqRegistroService.MAX_PAYLOAD + 3).endsWith("...");
    }

    private static Message mensajeEnDlq(String dlq, String cuerpo, Map<String, Object> muerte) {
        MessageProperties props = new MessageProperties();
        props.setConsumerQueue(dlq);
        if (muerte != null) {
            props.setHeader(MessageProperties.X_DEATH, List.of(muerte));
        }
        return new Message(cuerpo.getBytes(StandardCharsets.UTF_8), props);
    }
}
