# Instruções de setup

Guia para deixar a sua máquina pronta e criar o seu projeto. Para entender e usar a mensageria (filas e mensagens), veja o [`STEPS.md`](STEPS.md).

---

## 1. Estrutura do repositório

```
dev-web/
├── pom.xml              ← pom PAI: versões de Java, Spring Boot e Spring AI (Parte 1)
├── docker-compose.yml   ← RabbitMQ e Ollama (Parte 1)
├── contratos/           ← mensagens e configuração do RabbitMQ (Parte 1)
├── gateway/             ← Spring Boot Web + RabbitMQ + SSE (Parte 2)
├── worker/              ← Spring Boot sem Web, chama a LLM (Parte 3)
└── frontend/            ← React (Parte 4)
```

Cada projeto Java (`contratos`, `gateway`, `worker`) tem o **seu próprio `pom.xml`**, onde ficam as dependências dele. O `pom.xml` da raiz só define as versões, que todos herdam.

---

## 2. Pré-requisitos

| Ferramenta | Versão | Como conferir |
|---|---|---|
| Java (JDK) | **21** | `java -version` |
| Docker + Compose | recente | `docker compose version` |
| Node.js | 20 ou mais | `node -v` |

O Maven não precisa ser instalado: use o `./mvnw` da raiz (no Windows, `mvnw.cmd`).

---

## 3. Subir o RabbitMQ e o Ollama

Na raiz do repositório:

```bash
docker compose up -d             # sobe RabbitMQ + Ollama
docker compose up -d rabbitmq    # sobe só o RabbitMQ
docker compose down              # para tudo (os dados continuam salvos)
```

| Serviço | Endereço |
|---|---|
| RabbitMQ (usado pelo código) | `localhost:5672` |
| Painel do RabbitMQ | http://localhost:15672 |
| Ollama (usado pelo Worker) | `localhost:11434` |

**Usuário e senha do RabbitMQ:** `desweb` / `desweb`

> ⚠️ O Ollama ocupa cerca de **9 GB**. Só suba o Ollama se tiver pelo menos **10 GB livres**. Quem não for trabalhar no Worker pode subir só o RabbitMQ.

---

## 4. Criar o seu projeto (Gateway ou Worker)

**a) Gere o projeto no [start.spring.io](https://start.spring.io):**
Maven · Java 21 · Spring Boot 4.1.x · Group `br.com.tutoria` · Artifact `gateway` ou `worker`

- **Gateway:** `Spring Web` + `Spring for RabbitMQ` (não adicione `Spring Security` ainda)
- **Worker:** `Spring for RabbitMQ` + `Ollama` (não adicione `Spring Web`)

**b) Coloque o conteúdo do `.zip` dentro da sua pasta** (`gateway/pom.xml`, e não `gateway/gateway/pom.xml`). Apague do seu projeto o `mvnw`, o `mvnw.cmd`, a pasta `.mvn/` e o `.gitkeep`.

**c) No `pom.xml` do seu projeto**, troque o `<parent>` por este:

```xml
<parent>
    <groupId>br.com.tutoria</groupId>
    <artifactId>tutoria-ia</artifactId>
    <version>0.0.1-SNAPSHOT</version>
    <relativePath>../pom.xml</relativePath>
</parent>
```

E apague a propriedade `<java.version>`. No Worker, apague também o bloco `<dependencyManagement>` e a propriedade `<spring-ai.version>`.

**d) No `pom.xml` da raiz**, descomente o seu módulo:

```xml
<module>gateway</module>
```

**e) Teste**, na raiz:

```bash
./mvnw package -DskipTests
```

Se aparecer **BUILD SUCCESS**, está pronto. Próximo passo: [`STEPS.md`](STEPS.md).

---

## 5. Executar o Gateway (Parte 2)

O módulo `gateway` já está incluído no build da raiz. Com o RabbitMQ iniciado,
execute na raiz do repositório:

```powershell
.\mvnw.cmd install -DskipTests
.\mvnw.cmd -pl gateway spring-boot:run
```

O Gateway escuta na porta `8080`. As rotas `POST /perguntas` e `GET /stream`
exigem um `Principal` com o nome do usuário; chamadas sem essa identidade
recebem HTTP 401. A emissão e validação JWT serão integradas depois do
alinhamento com a Parte 1. O corpo do POST é `{"pergunta":"O que é escopo?"}`;
em caso de sucesso, o Gateway responde HTTP 202 com o `correlationId`.

O `GET /stream` mantém um emitter SSE por usuário e envia respostas como
eventos `resposta`. Conecte o stream antes de enviar perguntas. Para alterar
o timeout padrão de 30 minutos, configure `GATEWAY_SSE_TIMEOUT` em
milissegundos.

## Status da Parte 1

| | Entrega |
|---|---|
| ✅ | Estrutura do repositório e `pom.xml` raiz |
| ✅ | `docker-compose.yml` (RabbitMQ e Ollama) |
| ✅ | Módulo `contratos` (ver [`STEPS.md`](STEPS.md)) |
| ⏳ | Segurança JWT no Gateway |
| ⏳ | README final e diagrama |