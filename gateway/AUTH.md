# Segurança (JWT) no Gateway

Este arquivo explica como o Gateway usa o módulo `auth`, feito pela Parte 1. O módulo já traz pronto o login, a validação do token e a proteção dos endpoints. **O Gateway não precisa escrever nada de segurança.**

Para a mensageria (filas e mensagens), veja o [`STEPS.md`](../STEPS.md) na raiz.

---

## 1. O que o módulo `auth` entrega

- **Login:** o endpoint `POST /autenticacao/login`, que devolve um token JWT.
- **Proteção:** todos os outros endpoints do Gateway passam a exigir o token.
- **Identificação do usuário:** em cada requisição, o token é lido e o Gateway recebe pronto o nome do usuário logado.
- **CORS:** o React (`http://localhost:5173`) já está liberado.
- **SSE:** a configuração já permite o envio das respostas pela conexão SSE.

**Usuários de teste:**

| Usuário | Senha |
|---|---|
| `desweb` | `desweb` |
| `desweb2` | `desweb2` |

Existem dois usuários para que seja possível demonstrar que cada pessoa recebe só as próprias respostas.

---

## 2. Como adicionar ao Gateway

**a) Adicione a dependência** no `gateway/pom.xml`:

```xml
<dependency>
    <groupId>br.com.tutoria</groupId>
    <artifactId>auth</artifactId>
    <version>${project.version}</version>
</dependency>
```

Não é preciso adicionar o `spring-boot-starter-security` separadamente: ele já vem junto com o `auth`.

**b) Importe a configuração** na classe principal do Gateway, junto com a da mensageria:

```java
@SpringBootApplication
@Import({MensageriaConfig.class, SecurityConfig.class})
public class GatewayApplication { ... }
```

**c) Adicione ao `application.yml`** do Gateway:

```yaml
api:
  security:
    token:
      secret: troque-por-uma-chave-com-pelo-menos-32-caracteres

jwt:
  security:
    accessTokenExpiration: 7200
```

- `secret`: a chave que assina os tokens. Precisa ter **no mínimo 32 caracteres**, senão a aplicação não sobe.
- `accessTokenExpiration`: a validade do token, em **segundos** (7200 = 2 horas).

---

## 3. O que o Gateway precisa fazer

- **Para saber quem fez a requisição,** use `@AuthenticationPrincipal String userId` como parâmetro do método do controller. O valor é o nome do usuário logado (`desweb` ou `desweb2`).
- **No `POST /perguntas`,** use esse `userId` para preencher a `PerguntaMessage`. **Nunca** pegue o usuário de um campo enviado pelo React, senão um usuário poderia se passar por outro.
- **No endpoint do SSE,** use o mesmo `userId` como chave do mapa de conexões (`SseEmitter`). É assim que cada resposta chega só a quem perguntou.
- **Não crie outra configuração de segurança nem de CORS** no Gateway. Isso entraria em conflito com a do módulo `auth`. Se precisar mudar alguma regra, fale com a Parte 1.

---

## 4. O que o React (Parte 4) precisa enviar

- **Login:** `POST /autenticacao/login` com o JSON `{"usuario": "desweb", "senha": "desweb"}`. A resposta é `{"token": "..."}`. Com usuário ou senha errados, a resposta é **401**.
- **Todas as outras requisições** (enviar pergunta e abrir o SSE) precisam do cabeçalho `Authorization: Bearer <token>`.
- Sem token, ou com um token inválido ou expirado, a resposta é **401**, com uma mensagem em JSON.
- Para o SSE, use a biblioteca `@microsoft/fetch-event-source`, porque o `EventSource` nativo do navegador não permite enviar o cabeçalho `Authorization`.