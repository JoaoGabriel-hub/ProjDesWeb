package br.com.tutoria.worker.publisher;

import br.com.tutoria.contratos.RabbitNames;
import br.com.tutoria.contratos.RespostaMessage;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * Publica a resposta na respostas.exchange (passo 1.6). O Jackson converte a
 * RespostaMessage para JSON automaticamente (conversor da MensageriaConfig),
 * e o Spring AMQP envia a mensagem como persistente por padrão.
 */
@Component
public class RespostaPublisher {

    private final RabbitTemplate rabbitTemplate;

    public RespostaPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publicar(RespostaMessage resposta) {
        rabbitTemplate.convertAndSend(
                RabbitNames.RESPOSTAS_EXCHANGE,
                RabbitNames.RESPOSTAS_ROUTING_KEY,
                resposta
        );
    }
}
