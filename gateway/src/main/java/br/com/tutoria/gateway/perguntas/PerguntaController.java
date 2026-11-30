package br.com.tutoria.gateway.perguntas;

import br.com.tutoria.gateway.api.ApiError;
import br.com.tutoria.gateway.sse.SseEmitterRegistry;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

@RestController
public class PerguntaController {

    private final PerguntaPublisher perguntaPublisher;
    private final SseEmitterRegistry emitterRegistry;

    public PerguntaController(PerguntaPublisher perguntaPublisher, SseEmitterRegistry emitterRegistry) {
        this.perguntaPublisher = perguntaPublisher;
        this.emitterRegistry = emitterRegistry;
    }

    @PostMapping("/perguntas")
    public ResponseEntity<?> publicarPergunta(@RequestBody(required = false) PerguntaRequest request,
                                              @AuthenticationPrincipal String userId) {
        if (userId == null || userId.isBlank()) {
            return unauthorized();
        }
        if (request == null || request.pergunta() == null || request.pergunta().isBlank()) {
            return ResponseEntity.badRequest().body(new ApiError("O campo pergunta é obrigatório."));
        }

        String correlationId = perguntaPublisher.publicar(userId, request.pergunta().trim());
        return ResponseEntity.accepted().body(new PerguntaAccepted(correlationId));
    }

    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<?> abrirStream(@AuthenticationPrincipal String userId) {
        if (userId == null || userId.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        SseEmitter emitter = emitterRegistry.open(userId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-cache")
                .header("X-Accel-Buffering", "no")
                .body(emitter);
    }

    private ResponseEntity<ApiError> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ApiError("Autenticação obrigatória."));
    }
}
