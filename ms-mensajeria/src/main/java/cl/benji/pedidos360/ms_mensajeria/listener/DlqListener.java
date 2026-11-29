package cl.benji.pedidos360.ms_mensajeria.listener;

import cl.benji.pedidos360.ms_mensajeria.config.DlqListenerConfig;
import cl.benji.pedidos360.ms_mensajeria.service.DlqRegistroService;
import com.rabbitmq.client.Channel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Consume las 3 DLQ (notificaciones, documentos y auditoria) y registra cada
 * mensaje no entregado. Recibe el Message crudo y corre en un contenedor sin
 * conversor JSON (DlqListenerConfig): un payload invalido es justamente lo que
 * suele terminar aqui. Siempre hace ACK, para que un mensaje no quede
 * rebotando en la DLQ.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class DlqListener {

    private final DlqRegistroService dlqRegistroService;

    @RabbitListener(queues = {
            "${rabbitmq.dlq.notificaciones}",
            "${rabbitmq.dlq.documentos}",
            "${rabbitmq.dlq.auditoria}"
    }, concurrency = "1", containerFactory = DlqListenerConfig.DLQ_CONTAINER_FACTORY)
    public void recibir(Message message, Channel channel,
                        @Header(AmqpHeaders.DELIVERY_TAG) long tag) throws IOException {
        try {
            dlqRegistroService.registrar(message);
        } catch (Exception e) {
            log.error("No se pudo registrar un mensaje de la DLQ {}: {}",
                    message.getMessageProperties().getConsumerQueue(), e.getMessage());
        } finally {
            channel.basicAck(tag, false);
        }
    }
}
