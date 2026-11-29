package br.com.tutoria.gateway.perguntas;

import br.com.tutoria.contratos.PerguntaMessage;
import br.com.tutoria.contratos.RabbitNames;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
public class PerguntaPublisher {

    private final RabbitTemplate rabbitTemplate;

    public PerguntaPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public String publicar(String userId, String pergunta) {
        String correlationId = UUID.randomUUID().toString();
        PerguntaMessage message = new PerguntaMessage(
                correlationId,
                userId,
                pergunta,
                Instant.now()
        );

        rabbitTemplate.convertAndSend(
                RabbitNames.PERGUNTAS_EXCHANGE,
                RabbitNames.PERGUNTAS_ROUTING_KEY,
                message
        );
        return correlationId;
    }
}
