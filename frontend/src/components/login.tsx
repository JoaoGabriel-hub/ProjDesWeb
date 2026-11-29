import { useState, type FormEvent } from 'react';
import { login, USE_MOCK } from '../services/gateway';

interface LoginProps {
  onLoginSucesso: (token: string, usuario: string) => void;
}

export function Login({ onLoginSucesso }: LoginProps) {
  const [usuario, setUsuario] = useState('');
  const [senha, setSenha] = useState('');
  const [carregando, setCarregando] = useState(false);
  const [erro, setErro] = useState<string | null>(null);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const usuarioLimpo = usuario.trim();
    if (!usuarioLimpo || !senha || carregando) return;

    setCarregando(true);
    setErro(null);

    try {
      const token = await login(usuarioLimpo, senha);
      onLoginSucesso(token, usuarioLimpo);
    } catch (err) {
      setErro(err instanceof Error ? err.message : 'Erro ao fazer login.');
    } finally {
      setCarregando(false);
    }
  }

  return (
    <div className="login-container">
      <form className="login-box" onSubmit={handleSubmit}>
        <div className="login-topo">
          <h1>
            <em>Entrar</em>
          </h1>
          {USE_MOCK && <span className="tag">Modo simulado</span>}
        </div>

        <p className="login-sub">
          {USE_MOCK
            ? 'No modo simulado, qualquer usuário e senha funciona.'
            : 'Use suas credenciais para abrir sua sessão de tutoria.'}
        </p>

        <label className="campo">
          <span className="rotulo">Usuário</span>
          <input
            type="text"
            value={usuario}
            onChange={(e) => setUsuario(e.target.value)}
            placeholder="ex: aluno1"
            autoComplete="username"
            disabled={carregando}
          />
        </label>

        <label className="campo">
          <span className="rotulo">Senha</span>
          <input
            type="password"
            value={senha}
            onChange={(e) => setSenha(e.target.value)}
            placeholder="••••••••"
            autoComplete="current-password"
            disabled={carregando}
          />
        </label>

        {erro && <p className="erro">{erro}</p>}

        <button
          type="submit"
          className="btn-primario"
          disabled={carregando || !usuario.trim() || !senha}
        >
          {carregando ? 'Entrando...' : 'Entrar'}
        </button>
      </form>
    </div>
  );
}