package br.com.tutoria.gateway;

import br.com.tutoria.contratos.PerguntaMessage;
import br.com.tutoria.contratos.RabbitNames;
import br.com.tutoria.contratos.RespostaMessage;
import br.com.tutoria.gateway.sse.RespostaListener;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "api.security.token.secret=integration-test-signing-secret-key-at-least-32",
        "jwt.security.accessTokenExpiration=3600",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
@AutoConfigureMockMvc
class GatewayJwtIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RespostaListener respostaListener;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @Test
    void endpointsProtegidosRejeitamRequisicoesSemJwt() throws Exception {
        mockMvc.perform(post("/perguntas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pergunta\":\"Teste\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/stream"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginJwtAutorizaPostEUsuarioDoTokenVaiParaMensagemRabbit() throws Exception {
        String token = login("desweb", "desweb");

        MvcResult result = mockMvc.perform(post("/perguntas")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pergunta\":\"O que é escopo?\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.correlationId").isNotEmpty())
                .andReturn();

        String correlationId = JsonPath.read(
                result.getResponse().getContentAsString(),
                "$.correlationId"
        );
        var mensagemCaptor = forClass(PerguntaMessage.class);

        verify(rabbitTemplate).convertAndSend(
                eq(RabbitNames.PERGUNTAS_EXCHANGE),
                eq(RabbitNames.PERGUNTAS_ROUTING_KEY),
                mensagemCaptor.capture()
        );

        PerguntaMessage mensagem = mensagemCaptor.getValue();
        assertEquals(correlationId, mensagem.correlationId());
        assertEquals("desweb", mensagem.userId());
        assertEquals("O que é escopo?", mensagem.pergunta());
    }

    @Test
    void streamJwtEntregaSomenteRespostaDoUsuarioAutenticado() throws Exception {
        String token = login("desweb", "desweb");
        MvcResult stream = mockMvc.perform(get("/stream")
                        .header("Authorization", "Bearer " + token)
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isOk())
                .andExpect(request().asyncStarted())
                .andReturn();

        respostaListener.receberResposta(resposta("desweb2", "correlation-outro", "Não pertence"));
        respostaListener.receberResposta(resposta("desweb", "correlation-propria", "Resposta privada"));

        MvcResult completed = mockMvc.perform(asyncDispatch(stream))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM))
                .andReturn();

        String body = completed.getResponse().getContentAsString();
        assertTrue(body.contains("correlation-propria"));
        assertTrue(body.contains("Resposta privada"));
        assertFalse(body.contains("Não pertence"));
    }

    private String login(String usuario, String senha) throws Exception {
        MvcResult result = mockMvc.perform(post("/autenticacao/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"usuario":"%s","senha":"%s"}
                                """.formatted(usuario, senha)))
                .andExpect(status().isOk())
                .andReturn();

        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    private RespostaMessage resposta(String userId, String correlationId, String texto) {
        PerguntaMessage pergunta = new PerguntaMessage(
                correlationId,
                userId,
                "Pergunta de teste",
                Instant.now()
        );
        return RespostaMessage.sucesso(pergunta, texto);
    }
}
