package br.com.tutoria.auth;

import br.com.tutoria.auth.config.SecurityConfig;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testa o módulo auth: login, bloqueio sem token e reconhecimento do usuário pelo token.
 *
 * Termina em "Test": roda em todo ./mvnw package, porque não depende de nada externo
 * (nem RabbitMQ, nem Docker).
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthenticationTest {

    /** Simula o Gateway: importa a SecurityConfig, como a Parte 2 vai fazer. */
    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import({SecurityConfig.class, EndpointProtegido.class})
    static class AplicacaoDeTeste {
    }

    /** Endpoint falso, só para o teste: exige login e devolve quem está logado. */
    @RestController
    static class EndpointProtegido {
        @GetMapping("/teste/usuario-logado")
        String usuarioLogado(@AuthenticationPrincipal String usuario) {
            return usuario;
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    void loginComUsuarioESenhaCorretosDevolveToken() throws Exception {
        mockMvc.perform(post("/autenticacao/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"usuario": "desweb", "senha": "desweb"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void loginComSenhaErradaDevolve401() throws Exception {
        mockMvc.perform(post("/autenticacao/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"usuario": "desweb", "senha": "senha-errada"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void requisicaoSemTokenDevolve401() throws Exception {
        mockMvc.perform(get("/teste/usuario-logado"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void requisicaoComTokenFalsoDevolve401() throws Exception {
        mockMvc.perform(get("/teste/usuario-logado")
                        .header("Authorization", "Bearer token-inventado"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void requisicaoComTokenValidoReconheceOUsuario() throws Exception {
        String token = fazerLogin("desweb", "desweb");

        mockMvc.perform(get("/teste/usuario-logado")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string("desweb"));
    }

    @Test
    void cadaUsuarioEReconhecidoSeparadamente() throws Exception {
        String token = fazerLogin("desweb2", "desweb2");

        mockMvc.perform(get("/teste/usuario-logado")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string("desweb2"));
    }

    /** Faz login e devolve só o token, como o React vai fazer. */
    private String fazerLogin(String usuario, String senha) throws Exception {
        String resposta = mockMvc.perform(post("/autenticacao/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"usuario": "%s", "senha": "%s"}
                                """.formatted(usuario, senha)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return JsonPath.read(resposta, "$.token");
    }
}