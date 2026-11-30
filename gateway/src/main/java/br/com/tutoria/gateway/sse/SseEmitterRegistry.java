package br.com.tutoria.gateway.sse;

import br.com.tutoria.contratos.RespostaMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
public class SseEmitterRegistry {

    private final ConcurrentMap<String, SseEmitter> emitters = new ConcurrentHashMap<>();
    private final long timeoutMillis;

    public SseEmitterRegistry(@Value("${gateway.sse.timeout:1800000}") long timeoutMillis) {
        this.timeoutMillis = timeoutMillis;
    }

    public SseEmitter open(String userId) {
    SseEmitter emitter = open(userId, new SseEmitter(timeoutMillis));
    try {
        emitter.send(SseEmitter.event().comment("connected"));
    } catch (IOException | IllegalStateException exception) {
        emitters.remove(userId, emitter);
        emitter.completeWithError(exception);
        throw new IllegalStateException("Falha ao iniciar o stream SSE do usuário " + userId + ".", exception);
    }
    return emitter;
}

    SseEmitter open(String userId, SseEmitter emitter) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId não pode ser vazio.");
        }

        emitter.onCompletion(() -> emitters.remove(userId, emitter));
        emitter.onTimeout(() -> emitters.remove(userId, emitter));
        emitter.onError(error -> emitters.remove(userId, emitter));

        SseEmitter previous = emitters.put(userId, emitter);
        if (previous != null) {
            previous.complete();
        }
        return emitter;
    }

    public boolean deliver(RespostaMessage response) {
        SseEmitter emitter = emitters.get(response.userId());
        if (emitter == null) {
            return false;
        }

        synchronized (emitter) {
            if (emitters.get(response.userId()) != emitter) {
                return false;
            }

            try {
                emitter.send(SseEmitter.event()
                        .id(response.correlationId())
                        .name("resposta")
                        .data(response));
            } catch (IOException | IllegalStateException exception) {
                emitters.remove(response.userId(), emitter);
                emitter.completeWithError(exception);
                throw new SseDeliveryException(response.correlationId(), exception);
            }

            emitters.remove(response.userId(), emitter);
            emitter.complete();
            return true;
        }
    }
}
