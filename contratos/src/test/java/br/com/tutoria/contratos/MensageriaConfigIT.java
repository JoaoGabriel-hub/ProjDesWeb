package br.com.tutoria.contratos;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AnonymousQueue;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Teste de integração da MensageriaConfig com um RabbitMQ real.
 *
 * Termina em "IT" para NÃO rodar no ./mvnw package (que quebraria sem o
 * RabbitMQ ligado). Para rodar, com o RabbitMQ ligado:
 *   ./mvnw -pl contratos test -Dtest=MensageriaConfigIT
 *
 * Depois de rodar, as filas e exchanges aparecem no painel do RabbitMQ.
 */
@SpringBootTest
class MensageriaConfigIT {

    /** Simula uma aplicação (como o Gateway ou o Worker) que importa a MensageriaConfig. */
    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import(MensageriaConfig.class)
    static class AplicacaoDeTeste {
    }

    @Autowired
    private AmqpAdmin amqpAdmin;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Test
    void deveCriarTodasAsFilasNoRabbitMQ() {
        ((RabbitAdmin) amqpAdmin).initialize();

        assertNotNull(amqpAdmin.getQueueProperties(RabbitNames.PERGUNTAS_QUEUE));
        assertNotNull(amqpAdmin.getQueueProperties(RabbitNames.RESPOSTAS_QUEUE));
        assertNotNull(amqpAdmin.getQueueProperties(RabbitNames.PERGUNTAS_DLQ));
    }

    @Test
    void devePublicarEConsumirUmaPerguntaEmJson() {
        Queue filaDeTeste = new AnonymousQueue();
        String nomeFila = amqpAdmin.declareQueue(filaDeTeste);
        String routingKeyDeTeste = "it." + UUID.randomUUID();

        amqpAdmin.declareBinding(BindingBuilder
                .bind(filaDeTeste)
                .to(new DirectExchange(RabbitNames.PERGUNTAS_EXCHANGE))
                .with(routingKeyDeTeste));

        PerguntaMessage enviada = new PerguntaMessage(
                UUID.randomUUID().toString(),
                "usuario-teste",
                "O que é escopo?",
                Instant.now()
        );

        try {
            rabbitTemplate.convertAndSend(
                    RabbitNames.PERGUNTAS_EXCHANGE,
                    routingKeyDeTeste,
                    enviada
            );

            PerguntaMessage recebida = rabbitTemplate.receiveAndConvert(
                    nomeFila,
                    5000,
                    new ParameterizedTypeReference<>() {
                    }
            );

            assertNotNull(recebida);
            assertEquals(enviada.correlationId(), recebida.correlationId());
            assertEquals(enviada.userId(), recebida.userId());
            assertEquals(enviada.pergunta(), recebida.pergunta());
        } finally {
            amqpAdmin.deleteQueue(nomeFila);
        }
    }
}