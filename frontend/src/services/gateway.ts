import { fetchEventSource } from "@microsoft/fetch-event-source";
import type {
    PerguntaRequest,
    PerguntaResponse,
    RespostaMessage,
    StatusConexao,
} from '../types/conversa'

const BASE_URL = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080';
const ENDPOINT_PERGUNTAS = import.meta.env.VITE_ENDPOINT_PERGUNTAS ?? '/perguntas';
const ENDPOINT_SSE = import.meta.env.VITE_ENDPOINT_SSE ?? '/respostas/stream';
const ENDPOINT_LOGIN = import.meta.env.VITE_ENDPOINT_LOGIN ?? '/autenticacao/login';

export const USE_MOCK = import.meta.env.VITE_USE_MOCK === 'true';

let mockListener: ((msg: RespostaMessage) => void) | null = null;

function criarHeaders(token: string | null, extra?: Record<string, string>): Record<string, string> {
    const headers: Record<string, string> = { ...extra };
    if (token) {
        headers['Authorization'] = `Bearer ${token}`;
    }
    return headers;
}

// Autenticação (JWT)
export async function login(usuario: string, senha: string): Promise<string> {
    if (USE_MOCK) {
        await new Promise((resolve) => setTimeout(resolve, 300));
        return `mock-jwt-${usuario}`;
    }
    const response = await fetch(`${BASE_URL}${ENDPOINT_LOGIN}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json'},
        body: JSON.stringify({ usuario, senha }),
    });
    if (!response.ok){
        throw new Error(`Falha no login (HTTP ${response.status})`);
    }
    const data = (await response.json()) as {
        token?: string;
        accessToken?: string;
        jwt?: string;
    };
    const token = data.token ?? data.accessToken ?? data.jwt;
    if (!token) {
        throw new Error('Gateway não retornou um token JWT válido.')
    }

    return token;
}

export async function enviarPergunta(
    pergunta: string,
    token: string | null, 
): Promise<PerguntaResponse> {
    // Simulação para testar --> Gateway ainda não está pronto
    // TODO[David]: Remover após tudo estar concluído
    if (USE_MOCK) {
        const correlationId = crypto.randomUUID();

        setTimeout(() => {
            if (!mockListener) return;
            const simularErro = pergunta.toLocaleLowerCase().includes('erro');
            const respostaSimulada: RespostaMessage = simularErro ? {
                correlationId,
                userId: 'aluno-mock',
                resposta: null,
                sucesso: false,
                erro: 'Serviço de IA indisponível no momento (simulando).',
                respondidaEm: new Date().toISOString(),
            } 
            : {
                correlationId,
                userId: 'aluno-mock',
                // Resposta aleatória, só pra testar... 
                resposta: `Se você recebeu essa mensagem então o sistema está funcionando!`,
                sucesso: true,
                erro: null,
                respondidaEm: new Date().toISOString(),
            };

            mockListener(respostaSimulada);
        }, 2000);
        return { correlationId };
    }

    const body: PerguntaRequest = { pergunta };
    const response = await fetch(`${BASE_URL}${ENDPOINT_PERGUNTAS}`, {
        method: 'POST',
        headers: criarHeaders(token, { 'Content-Type': 'application/json'}),
        body: JSON.stringify(body),
    });

    if(!response.ok) {
        throw new Error(`Erro ao enviar pergunta (HTTP ${response.status})`);
    }

    return (await response.json()) as PerguntaResponse;
}

interface ConectarSSEOptions {
    token: string | null;
    onResposta: (mensagem: RespostaMessage) => void;
    onStatus: (status: StatusConexao) => void;
}

class ErroFatalSSE extends Error {}


export function conectarRespostasSSE({
  token,
  onResposta,
  onStatus,
}: ConectarSSEOptions): () => void {
  if (USE_MOCK) {
    mockListener = onResposta;
    onStatus('conectado');
    return () => {
      mockListener = null;
      onStatus('desconectado');
    };
  }

  let ativo = true;
  let controller = new AbortController();
  let timerReconexao: number | undefined;

  // Remove "last-event-id" nas reconexões porque o CORS do módulo auth
  // libera apenas Authorization, Content-Type e Accept.
  const fetchSemLastEventId: typeof fetch = (input, init) => {
    const headers = new Headers(init?.headers);
    headers.delete('last-event-id');
    return fetch(input, { ...init, headers });
  };

  function abrirConexao() {
    if (!ativo) return;

    controller = new AbortController();
    onStatus('conectando');

    fetchEventSource(`${BASE_URL}${ENDPOINT_SSE}`, {
      method: 'GET',
      headers: criarHeaders(token, { Accept: 'text/event-stream' }),
      signal: controller.signal,
      openWhenHidden: true,
      fetch: fetchSemLastEventId,

      async onopen(response) {
        if (response.ok) {
          onStatus('conectado');
          return;
        }
        if (response.status === 401 || response.status === 403) {
          throw new ErroFatalSSE('Sessão expirada ou token JWT inválido.');
        }
        throw new Error(`Falha ao abrir SSE (HTTP ${response.status})`);
      },

      onmessage(event) {
        if (!event.data) return;
        try {
          const mensagem = JSON.parse(event.data) as RespostaMessage;
          onResposta(mensagem);
        } catch (err) {
          console.error('Erro ao ler JSON vindo do SSE:', err, event.data);
        }
      },

      onclose() {
        if (ativo) {
          onStatus('conectando');
          timerReconexao = window.setTimeout(abrirConexao, 50);
        }
      },

      onerror(err) {
        onStatus('erro');
        if (err instanceof ErroFatalSSE) {
          throw err;
        }
      },
    }).catch((err) => {
      console.error('Conexão SSE encerrada:', err);
    });
  }

  abrirConexao();

  return () => {
    ativo = false;
    window.clearTimeout(timerReconexao);
    controller.abort();
    onStatus('desconectado');
  };
}