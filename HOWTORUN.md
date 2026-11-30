# Guia de execução — Sistema de Tutoria com IA

Este guia explica como executar o sistema completo:

```text
React → Gateway → RabbitMQ → Worker → Ollama
Ollama → Worker → RabbitMQ → Gateway → SSE → React  
```

Execute os comandos Maven a partir da **raiz do repositório**, onde fica o `pom.xml` principal. No Windows, use PowerShell ou o terminal integrado do VS Code.

## 1. Pré-requisitos

- Java JDK 21
- Docker Desktop com Docker Compose
- Node.js 20 ou superior
- Acesso à internet na primeira execução, para baixar dependências Maven e o modelo Ollama

## 2. Iniciar RabbitMQ e Ollama

Na raiz do repositório, inicie os dois serviços:

```powershell
docker compose up -d rabbitmq ollama
docker compose ps
```

O Compose mantém os dados em volumes Docker, então o modelo Ollama não precisa ser baixado novamente após cada reinicialização.

Baixe o modelo usado pelo Worker:

```powershell
docker compose exec ollama ollama pull llama3.2
```

Opcionalmente, teste o Ollama diretamente:

```powershell
docker compose exec ollama ollama run llama3.2 "Explique escopo em programação em uma frase."
```

Espere a resposta do modelo antes de continuar. A primeira instalação do modelo pode levar alguns minutos e exige espaço em disco.

Endereços locais:

| Serviço | Endereço |
|---|---|
| RabbitMQ AMQP | `localhost:5672` |
| Painel RabbitMQ | <http://localhost:15672> |
| Ollama | `localhost:11434` |

Credenciais demonstrativas do RabbitMQ: `desweb` / `desweb`.

## 3. Compilar os módulos Java

Ainda na raiz do repositório:

```powershell
.\mvnw.cmd install -DskipTests
```

Esse passo instala os módulos locais, como `contratos` e `auth`, necessários para executar Gateway e Worker separadamente. Aguarde `BUILD SUCCESS`.

## 4. Iniciar o Gateway e o Worker

Abra **dois terminais** na raiz do repositório e mantenha ambos abertos.

Terminal 1 — Gateway:

```powershell
.\mvnw.cmd -pl gateway spring-boot:run
```

Terminal 2 — Worker:

```powershell
.\mvnw.cmd -pl worker spring-boot:run
```

O Gateway recebe perguntas e as publica no RabbitMQ. O Worker consome `perguntas.queue`, chama o Ollama e publica a resposta em `respostas.queue`. O Gateway consome essa fila e entrega a resposta ao usuário por SSE.

## 5. Iniciar o frontend

Não é necessário criar `frontend/.env.local` para a configuração padrão. O frontend já usa estes valores por padrão:

```env
VITE_API_BASE_URL=http://localhost:8080
VITE_ENDPOINT_LOGIN=/autenticacao/login
VITE_ENDPOINT_PERGUNTAS=/perguntas
VITE_ENDPOINT_SSE=/stream
```

O modo simulado também fica desligado por padrão. A configuração abaixo é **opcional**: crie `frontend/.env.local` somente se quiser sobrescrever algum valor ou forçar explicitamente o modo real:

```env
VITE_USE_MOCK=false
VITE_API_BASE_URL=http://localhost:8080
VITE_ENDPOINT_LOGIN=/autenticacao/login
VITE_ENDPOINT_PERGUNTAS=/perguntas
VITE_ENDPOINT_SSE=/stream
```

Para testar apenas a interface, sem Gateway/Worker, use `VITE_USE_MOCK=true`. Se criar ou alterar `.env.local`, reinicie o Vite para aplicar as variáveis.

O CORS do módulo `auth` permite a origem `http://localhost:5173`. Por isso, mantenha o Vite nessa porta. Se ela estiver ocupada, encerre o processo que a utiliza em vez de trocar a origem sem ajustar a configuração CORS compartilhada.

Em outro terminal:

```powershell
cd .\frontend
npm.cmd ci
npm.cmd run dev -- --host localhost --port 5173 --strictPort
```

Abra <http://localhost:5173> e entre com uma das credenciais demonstrativas:

| Usuário | Senha |
|---|---|
| `desweb` | `desweb` |
| `desweb2` | `desweb2` |

Essas credenciais são para demonstração e não devem ser usadas em produção.

## 6. Testar o fluxo completo

1. Confirme no frontend que o status mostra **SSE conectado**.
2. Envie uma pergunta, por exemplo: `O que é escopo em programação?`.
3. O POST `/perguntas` deve ser aceito e a pergunta deve aparecer como aguardando.
4. No terminal do Worker, confirme que a pergunta foi recebida e processada.
5. A resposta da IA deve aparecer na conversa com o mesmo `correlationId`.

No DevTools do navegador, a requisição `GET /stream` deve retornar `200` com `Content-Type: text/event-stream`. Ela permanecer como `Pending` é normal: o stream fica aberto para receber eventos.

Para verificar as filas e consumidores no RabbitMQ:

```powershell
docker compose exec rabbitmq rabbitmqctl list_queues name messages consumers
```

Durante a execução, `perguntas.queue` e `respostas.queue` devem ter consumidores ativos. O contador de mensagens pode voltar a zero após o consumo.

## 7. Problemas comuns

- **Ollama informa que o modelo não existe:** execute novamente `docker compose exec ollama ollama pull llama3.2`.
- **Worker não conecta ao Ollama ou RabbitMQ:** confira `docker compose ps` e os logs no terminal do Worker. Os serviços Java são executados no host e usam as portas publicadas pelo Compose.
- **Gateway não encontra `auth` ou `contratos`:** rode `.\mvnw.cmd install -DskipTests` na raiz antes de iniciar os módulos.
- **Erro CORS:** confirme que o frontend está em `http://localhost:5173`; `localhost` e `127.0.0.1` são origens diferentes.
- **HTTP 401 ao abrir `localhost:8080` no navegador:** esperado. O Gateway é uma API e as rotas protegidas exigem JWT; faça login pela interface.
- **A pergunta fica aguardando:** confira os terminais do Worker e Gateway e o estado das filas. Se o Worker informar falha do Ollama, verifique se o modelo `llama3.2` foi baixado.
- **PowerShell bloqueia `npm.ps1`:** use `npm.cmd`, como nos comandos acima.

## 8. Encerrar

Use `Ctrl+C` nos terminais do frontend, Gateway e Worker. Para parar os containers:

```powershell
docker compose down
```

Isso mantém os volumes e o modelo baixado. Não use `docker compose down -v`, a menos que queira apagar também os dados persistidos.
