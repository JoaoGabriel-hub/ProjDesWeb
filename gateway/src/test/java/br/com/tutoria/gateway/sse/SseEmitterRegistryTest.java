package br.com.tutoria.gateway.sse;

import br.com.tutoria.contratos.PerguntaMessage;
import br.com.tutoria.contratos.RespostaMessage;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SseEmitterRegistryTest {

    @Test
    void deveEntregarRespostaSomenteAoEmitterDoUsuarioCorrespondente() {
        SseEmitterRegistry registry = new SseEmitterRegistry(60_000);
        RecordingEmitter aluno1 = new RecordingEmitter();
        RecordingEmitter aluno2 = new RecordingEmitter();
        registry.open("aluno-1", aluno1);
        registry.open("aluno-2", aluno2);

        assertTrue(registry.deliver(resposta("aluno-1", "pergunta-1")));

        assertEquals(1, aluno1.sendCount);
        assertEquals(0, aluno2.sendCount);
        assertEquals(1, aluno1.completionCount);
        assertTrue(registry.deliver(resposta("aluno-2", "pergunta-2")));
        assertEquals(1, aluno2.sendCount);
    }

    @Test
    void deveInformarQuandoNaoHaStreamAtivoParaOUsuario() {
        SseEmitterRegistry registry = new SseEmitterRegistry(60_000);

        assertFalse(registry.deliver(resposta("aluno-offline", "pergunta-1")));
    }

    @Test
    void deveRemoverEmitterDepoisDeEntregarResposta() {
        SseEmitterRegistry registry = new SseEmitterRegistry(60_000);
        RecordingEmitter emitter = new RecordingEmitter();
        registry.open("aluno-1", emitter);

        assertTrue(registry.deliver(resposta("aluno-1", "pergunta-1")));

        assertFalse(registry.deliver(resposta("aluno-1", "pergunta-1")));
        assertEquals(1, emitter.sendCount);
        assertEquals(1, emitter.completionCount);
    }

    private RespostaMessage resposta(String userId, String correlationId) {
        PerguntaMessage pergunta = new PerguntaMessage(
                correlationId,
                userId,
                "Pergunta de teste",
                Instant.now()
        );
        return RespostaMessage.sucesso(pergunta, "Resposta");
    }

    private static class RecordingEmitter extends SseEmitter {
        private int sendCount;
        private int completionCount;

        private RecordingEmitter() {
            super(60_000L);
        }

        @Override
        public void send(SseEventBuilder builder) {
            sendCount++;
        }

        @Override
        public void complete() {
            completionCount++;
            super.complete();
        }
    }
}
