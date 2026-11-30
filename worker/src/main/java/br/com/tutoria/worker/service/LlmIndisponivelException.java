package br.com.tutoria.worker.service;

/** Lançada quando a LLM não respondeu depois de todas as tentativas. */
public class LlmIndisponivelException extends RuntimeException {

    public LlmIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
