package br.com.tutoria.gateway.sse;

public class SseDeliveryException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public SseDeliveryException(String correlationId, Throwable cause) {
        super("Falha ao enviar a resposta " + correlationId + " pelo SSE.", cause);
    }
}
