import { useEffect, useState, type FormEvent } from 'react';
import Markdown from 'react-markdown';
import { Login } from './components/login';
import {
  conectarRespostasSSE,
  enviarPergunta,
  USE_MOCK,
} from './services/gateway';
import type {
  InteracaoConversa,
  RespostaMessage,
  StatusConexao,
} from './types/conversa';

const REQUIRE_AUTH = import.meta.env.VITE_REQUIRE_AUTH !== 'false';
const STORAGE_TOKEN = 'tutoria_token';
const STORAGE_USUARIO = 'tutoria_usuario';

const LABEL_CONEXAO: Record<StatusConexao, string> = {
  conectado: 'SSE conectado',
  conectando: 'Conectando...',
  desconectado: 'Desconectado',
  erro: 'Erro no SSE',
};

function App() {
  const [token, setToken] = useState<string | null>(() =>
    localStorage.getItem(STORAGE_TOKEN),
  );
  const [usuario, setUsuario] = useState<string | null>(() =>
    localStorage.getItem(STORAGE_USUARIO),
  );
  const [interacoes, setInteracoes] = useState<InteracaoConversa[]>([]);
  const [textoPergunta, setTextoPergunta] = useState('');
  const [enviando, setEnviando] = useState(false);
  const [erroEnvio, setErroEnvio] = useState<string | null>(null);
  const [statusConexao, setStatusConexao] =
    useState<StatusConexao>('desconectado');

  useEffect(() => {
    if (REQUIRE_AUTH && !token) {
      return;
    }

    const desconectar = conectarRespostasSSE({
      token,
      onStatus: setStatusConexao,
      onResposta: (msg: RespostaMessage) => {
        setInteracoes((listaAtual) =>
          listaAtual.map((item) => {
            if (item.correlationId !== msg.correlationId) {
              return item;
            }
            return {
              ...item,
              status: msg.sucesso ? 'respondida' : 'erro',
              resposta: msg.resposta ?? undefined,
              erro: msg.erro ?? undefined,
              respondidaEm: msg.respondidaEm,
            };
          }),
        );
      },
    });

    return () => {
      desconectar();
    };
  }, [token]);

  function handleLoginSucesso(novoToken: string, nomeUsuario: string) {
    localStorage.setItem(STORAGE_TOKEN, novoToken);
    localStorage.setItem(STORAGE_USUARIO, nomeUsuario);
    setToken(novoToken);
    setUsuario(nomeUsuario);
  }

  function handleLogout() {
    localStorage.removeItem(STORAGE_TOKEN);
    localStorage.removeItem(STORAGE_USUARIO);
    setToken(null);
    setUsuario(null);
    setInteracoes([]);
    setErroEnvio(null);
  }

  async function handleEnviar(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const perguntaLimpa = textoPergunta.trim();
    if (!perguntaLimpa || enviando) return;

    setEnviando(true);
    setErroEnvio(null);

    try {
      const { correlationId } = await enviarPergunta(perguntaLimpa, token);

      const novaInteracao: InteracaoConversa = {
        correlationId,
        pergunta: perguntaLimpa,
        status: 'aguardando',
        criadoEm: new Date().toISOString(),
      };

      setInteracoes((listaAtual) => [...listaAtual, novaInteracao]);
      setTextoPergunta('');
    } catch (err) {
      setErroEnvio(
        err instanceof Error ? err.message : 'Erro ao enviar pergunta.',
      );
    } finally {
      setEnviando(false);
    }
  }

  if (REQUIRE_AUTH && !token) {
    return <Login onLoginSucesso={handleLoginSucesso} />;
  }

  return (
    <div className="container">
      <header className="header">
        <h1>
          <em>Conversa</em>
        </h1>

        <div className="status-grupo">
          {USE_MOCK && <span className="tag">Modo simulado</span>}
          <span className={`tag tag-${statusConexao}`}>
            {LABEL_CONEXAO[statusConexao]}
          </span>
          {usuario && <span className="tag">{usuario}</span>}
          {REQUIRE_AUTH && (
            <button type="button" className="btn-sair" onClick={handleLogout}>
              Sair
            </button>
          )}
        </div>
      </header>

      <main className="lista">
        {interacoes.length === 0 ? (
          <p className="vazio">
            Digite sua dúvida abaixo para começar.
            {USE_MOCK && ' (Use a palavra "erro" para testar uma falha.)'}
          </p>
        ) : (
          interacoes.map((item) => (
            <article key={item.correlationId} className="item">
              <div className="pergunta">
                <span className="rotulo">Você</span>
                <p>{item.pergunta}</p>
              </div>

              <div className="resposta">
                <span className="rotulo">IA</span>

                {item.status === 'aguardando' && (
                  <p className="aguardando">Processando na fila da IA...</p>
                )}

                {item.status === 'respondida' && item.resposta && (
                  <div className="markdown">
                    <Markdown>{item.resposta}</Markdown>
                  </div>
                )}

                {item.status === 'erro' && (
                  <p className="erro">
                    {item.erro ?? 'Não foi possível obter uma resposta.'}
                  </p>
                )}
              </div>
            </article>
          ))
        )}
      </main>

      <form className="formulario" onSubmit={handleEnviar}>
        {erroEnvio && <p className="erro">{erroEnvio}</p>}
        <div className="linha-input">
          <input
            type="text"
            value={textoPergunta}
            onChange={(e) => setTextoPergunta(e.target.value)}
            placeholder="Digite sua dúvida (ex: O que é escopo?)"
            disabled={enviando}
          />
          <button type="submit" disabled={enviando || !textoPergunta.trim()}>
            {enviando ? 'Enviando...' : 'Enviar'}
          </button>
        </div>
      </form>
    </div>
  );
}

export default App;