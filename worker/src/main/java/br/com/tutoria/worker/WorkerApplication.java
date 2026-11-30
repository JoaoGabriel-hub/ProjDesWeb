package br.com.tutoria.worker;

import br.com.tutoria.contratos.MensageriaConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

/**
 * Ponto de entrada do Worker (Parte 3).
 *
 * Não há spring-boot-starter-web: a aplicação continua viva porque o
 * @RabbitListener mantém a conexão com o RabbitMQ aberta.
 *
 * O @Import é necessário porque a MensageriaConfig está em outro pacote
 * (br.com.tutoria.contratos), que o Spring não encontraria sozinho.
 * Ela cria as filas, exchanges, bindings, a DLQ e o conversor JSON.
 */
@SpringBootApplication
@Import(MensageriaConfig.class)
public class WorkerApplication {

    public static void main(String[] args) {
        SpringApplication.run(WorkerApplication.class, args);
    }
}
