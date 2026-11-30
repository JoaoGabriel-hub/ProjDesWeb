package br.com.tutoria.gateway.perguntas;

import br.com.tutoria.contratos.PerguntaMessage;
import br.com.tutoria.contratos.RabbitNames;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class PerguntaPublisherTest {

    @Test
    void devePublicarMensagemComCorrelationIdEUsuarioNaExchangeDePerguntas() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        PerguntaPublisher publisher = new PerguntaPublisher(rabbitTemplate);
        var mensagemCaptor = forClass(PerguntaMessage.class);

        String correlationId = publisher.publicar("aluno-1", "O que é escopo?");

        assertNotNull(correlationId);
        assertEquals(correlationId, UUID.fromString(correlationId).toString());
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitNames.PERGUNTAS_EXCHANGE),
                eq(RabbitNames.PERGUNTAS_ROUTING_KEY),
                mensagemCaptor.capture()
        );
        PerguntaMessage mensagem = mensagemCaptor.getValue();
        assertEquals(correlationId, mensagem.correlationId());
        assertEquals("aluno-1", mensagem.userId());
        assertEquals("O que é escopo?", mensagem.pergunta());
        assertNotNull(mensagem.criadaEm());
    }
}
