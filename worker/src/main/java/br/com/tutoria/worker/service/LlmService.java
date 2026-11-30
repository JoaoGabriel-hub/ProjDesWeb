package br.com.tutoria.worker.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Chamada bloqueante à LLM via Spring AI (passo 1.4) com retry (passo 1.5).
 *
 * O retry é feito aqui, de forma explícita: se a chamada falhar (rate limit,
 * Ollama fora do ar, resposta vazia...), espera o intervalo configurado e
 * tenta de novo. Esgotadas as tentativas, lança LlmIndisponivelException.
 *
 * O retry interno do Spring AI fica desligado no application.properties
 * (spring.ai.retry.max-attempts=1) para as tentativas não se multiplicarem.
 */
@Service
public class LlmService {

    private static final Logger log = LoggerFactory.getLogger(LlmService.class);

    private final ChatClient chatClient;
    private final int maxTentativas;
    private final long intervaloRetryMs;

    public LlmService(ChatModel chatModel,
                      @Value("${worker.llm.max-tentativas:3}") int maxTentativas,
                      @Value("${worker.llm.intervalo-retry-ms:2000}") long intervaloRetryMs) {
        this.chatClient = ChatClient.create(chatModel);
        this.maxTentativas = Math.max(1, maxTentativas);
        this.intervaloRetryMs = intervaloRetryMs;
    }

    public String perguntar(String prompt) {
        Exception ultimoErro = null;

        for (int tentativa = 1; tentativa <= maxTentativas; tentativa++) {
            try {
                String texto = chatClient.prompt().user(prompt).call().content();
                if (texto == null || texto.isBlank()) {
                    throw new IllegalStateException("A LLM devolveu uma resposta vazia");
                }
                return texto;
            } catch (Exception e) {
                ultimoErro = e;
                log.warn("Falha ao chamar a LLM (tentativa {}/{}): {}", tentativa, maxTentativas, e.getMessage());
                if (tentativa < maxTentativas) {
                    esperar();
                }
            }
        }

        throw new LlmIndisponivelException(
                "A LLM não respondeu após " + maxTentativas + " tentativas", ultimoErro);
    }

    private void esperar() {
        try {
            Thread.sleep(intervaloRetryMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmIndisponivelException("Worker interrompido durante o retry", e);
        }
    }
}
