package br.com.tutoria.worker.listener;

import br.com.tutoria.contratos.PerguntaMessage;
import br.com.tutoria.contratos.RabbitNames;
import br.com.tutoria.contratos.RespostaMessage;
import br.com.tutoria.worker.publisher.RespostaPublisher;
import br.com.tutoria.worker.service.LlmIndisponivelException;
import br.com.tutoria.worker.service.LlmService;
import br.com.tutoria.worker.service.PromptService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Orquestra o fluxo do Worker (passos 1.1 a 1.6 da especificação):
 * consome a pergunta, enriquece o prompt, chama a LLM e publica a resposta.
 *
 * Regra de erros:
 *  - LLM indisponível mesmo depois do retry -> publica RespostaMessage.falha(),
 *    para o React mostrar o erro em vez de esperar para sempre.
 *  - Qualquer outra exceção (ex.: RabbitMQ caiu na hora de publicar) sobe
 *    para o Spring AMQP. Com default-requeue-rejected=false, a pergunta
 *    vai para a perguntas.dlq em vez de voltar para a fila em loop.
 */
@Component
public class PerguntaListener {

    private static final Logger log = LoggerFactory.getLogger(PerguntaListener.class);

    private final PromptService promptService;
    private final LlmService llmService;
    private final RespostaPublisher publisher;

    public PerguntaListener(PromptService promptService,
                            LlmService llmService,
                            RespostaPublisher publisher) {
        this.promptService = promptService;
        this.llmService = llmService;
        this.publisher = publisher;
    }

    @RabbitListener(queues = RabbitNames.PERGUNTAS_QUEUE)
    public void processar(PerguntaMessage pergunta) {
        log.info("Pergunta recebida (correlationId={})", pergunta.correlationId());

        RespostaMessage resposta;

        if (pergunta.pergunta() == null || pergunta.pergunta().isBlank()) {
            resposta = RespostaMessage.falha(pergunta, "A pergunta está vazia.");
        } else {
            try {
                String prompt = promptService.enriquecer(pergunta.pergunta());
                String texto = llmService.perguntar(prompt);
                resposta = RespostaMessage.sucesso(pergunta, texto);
            } catch (LlmIndisponivelException e) {
                log.error("LLM indisponível (correlationId={}): {}", pergunta.correlationId(), e.getMessage());
                resposta = RespostaMessage.falha(pergunta, "Serviço de IA indisponível. Tente novamente em instantes.");
            }
        }

        publisher.publicar(resposta);
        log.info("Resposta publicada (correlationId={}, sucesso={})", resposta.correlationId(), resposta.sucesso());
    }
}
