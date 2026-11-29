package br.com.tutoria.worker.service;

import org.springframework.stereotype.Service;

/**
 * Enriquecimento do prompt (passo 1.3 da especificação): envelopa a pergunta
 * do usuário na "máscara" de tutor acadêmico de Ciência da Computação.
 */
@Service
public class PromptService {

    public String enriquecer(String pergunta) {
        return "Levando em conta que você é um tutor acadêmico de Ciência da Computação, "
                + "responda de forma didática e em português do Brasil à seguinte pergunta: "
                + pergunta;
    }
}
