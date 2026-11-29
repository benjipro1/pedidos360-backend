package cl.benji.pedidos360.ms_mensajeria.config;

import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.SimpleMessageConverter;
import org.springframework.boot.amqp.autoconfigure.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Contenedor propio para DlqListener. Usa las mismas propiedades que el
 * contenedor por defecto (ACK manual, prefetch), pero con SimpleMessageConverter
 * en vez del conversor JSON: a una DLQ llegan justamente los mensajes que no
 * se pudieron leer, como un JSON invalido. Con el conversor JSON, esos
 * mensajes fallarian de nuevo antes de registrarse y quedarian sin ACK.
 */
@Configuration
public class DlqListenerConfig {

    public static final String DLQ_CONTAINER_FACTORY = "dlqListenerContainerFactory";

    @Bean(DLQ_CONTAINER_FACTORY)
    SimpleRabbitListenerContainerFactory dlqListenerContainerFactory(
            SimpleRabbitListenerContainerFactoryConfigurer configurer, ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        factory.setMessageConverter(new SimpleMessageConverter());
        return factory;
    }
}
