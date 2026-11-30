package br.com.tutoria.gateway;

import br.com.tutoria.auth.config.SecurityConfig;
import br.com.tutoria.contratos.MensageriaConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({MensageriaConfig.class, SecurityConfig.class})
public class GatewayApplication {

	public static void main(String[] args) {
		SpringApplication.run(GatewayApplication.class, args);
	}

}
