package br.com.tutoria.gateway.sse;

import br.com.tutoria.contratos.RabbitNames;
import br.com.tutoria.contratos.RespostaMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class RespostaListener {

    private static final Logger log = LoggerFactory.getLogger(RespostaListener.class);

    private final SseEmitterRegistry emitterRegistry;

    public RespostaListener(SseEmitterRegistry emitterRegistry) {
        this.emitterRegistry = emitterRegistry;
    }

    @RabbitListener(queues = RabbitNames.RESPOSTAS_QUEUE)
    public void receberResposta(RespostaMessage response) {
        if (response == null || response.userId() == null || response.userId().isBlank()) {
            log.error("Mensagem de resposta inválida recebida da fila {}.", RabbitNames.RESPOSTAS_QUEUE);
            return;
        }

        try {
            if (!emitterRegistry.deliver(response)) {
                log.warn("Resposta {} não entregue: usuário {} não possui stream SSE ativo.",
                        response.correlationId(), response.userId());
            }
        } catch (SseDeliveryException exception) {
            log.error("Resposta {} não pôde ser entregue via SSE; a mensagem será confirmada para evitar reenvio infinito.",
                    response.correlationId(), exception);
        }
    }
}
