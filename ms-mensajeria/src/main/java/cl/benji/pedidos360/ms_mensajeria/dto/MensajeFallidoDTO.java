package cl.benji.pedidos360.ms_mensajeria.dto;

import java.time.Instant;

/**
 * Registro de un mensaje que llego a una DLQ. Los datos de origen salen de
 * la cabecera x-death que RabbitMQ agrega al hacer dead-lettering.
 *
 * @param dlq             cola de carta muerta donde se leyo el mensaje
 * @param colaOrigen      cola donde fallo el procesamiento
 * @param exchangeOrigen  exchange por el que habia llegado a la cola de origen
 * @param routingKey      routing key original del mensaje
 * @param motivo          rejected, expired, maxlen o delivery_limit
 * @param intentos        veces que el mensaje murio en la cola de origen
 * @param payload         cuerpo del mensaje (recortado a 500 caracteres)
 * @param registradoEn    momento en que ms-mensajeria lo registro
 */
public record MensajeFallidoDTO(
        String dlq,
        String colaOrigen,
        String exchangeOrigen,
        String routingKey,
        String motivo,
        long intentos,
        String payload,
        Instant registradoEn) {
}
