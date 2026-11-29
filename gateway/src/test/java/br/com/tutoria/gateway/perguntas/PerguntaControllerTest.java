package br.com.tutoria.gateway.perguntas;

import br.com.tutoria.gateway.sse.SseEmitterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.security.Principal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PerguntaControllerTest {

    private PerguntaPublisher publisher;
    private SseEmitterRegistry emitterRegistry;
    private PerguntaController controller;

    @BeforeEach
    void setUp() {
        publisher = mock(PerguntaPublisher.class);
        emitterRegistry = mock(SseEmitterRegistry.class);
        controller = new PerguntaController(publisher, emitterRegistry);
    }

    @Test
    void devePublicarPerguntaComIdDoPrincipalEDevolverCorrelationId() {
        when(publisher.publicar("aluno-1", "O que é escopo?")).thenReturn("correlation-1");

        var response = controller.publicarPergunta(new PerguntaRequest(" O que é escopo? "), principal("aluno-1"));

        assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
        PerguntaAccepted body = assertInstanceOf(PerguntaAccepted.class, response.getBody());
        assertEquals("correlation-1", body.correlationId());
        verify(publisher).publicar("aluno-1", "O que é escopo?");
    }

    @Test
    void deveRejeitarPerguntaSemPrincipalSemPublicar() {
        var response = controller.publicarPergunta(new PerguntaRequest("O que é escopo?"), null);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        verify(publisher, never()).publicar(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString()
        );
    }

    @Test
    void deveRejeitarPerguntaVazia() {
        var response = controller.publicarPergunta(new PerguntaRequest("   "), principal("aluno-1"));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verify(publisher, never()).publicar(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString()
        );
    }

    @Test
    void deveRejeitarStreamSemPrincipal() {
        var response = controller.abrirStream(null);

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertNull(response.getBody());
        verify(emitterRegistry, never()).open(org.mockito.ArgumentMatchers.anyString());
    }

    private Principal principal(String userId) {
        return () -> userId;
    }
}
