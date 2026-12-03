import { useEffect, useState } from 'react'
import { consultarSessao, encerrarSessao, ErroApi, iniciarSessao } from './sessao.js'
import CriarConta from './CriarConta.jsx'
import PortalAcademico from './PortalAcademico.jsx'

const areas = {
  ALUNO: { caminho: '/aluno', perfil: 'Aluno', titulo: 'Portal do aluno' },
  PROFESSOR: { caminho: '/professor', perfil: 'Professor', titulo: 'Portal do professor' },
  SECRETARIA: { caminho: '/secretaria', perfil: 'Secretaria', titulo: 'Secretaria acadêmica' },
}

function navegar(caminho) {
  if (window.location.pathname !== caminho) {
    window.history.replaceState(null, '', caminho)
  }
}

function mensagem(erro) {
  return erro instanceof ErroApi ? erro.message : 'Não foi possível conectar ao portal. Tente novamente.'
}

function Marca() {
  return (
    <div className="marca">
      <span className="marca-simbolo" aria-hidden="true"><i /><i /><i /></span>
      <span>matricule</span>
    </div>
  )
}

function Acesso({ children }) {
  return (
    <main className="acesso">
      <header className="apresentacao">
        <Marca />
        <div className="chamada">
          <p className="rotulo">Portal acadêmico</p>
          <p className="titulo-portal">Sistema de<br />matrículas</p>
          <p className="descricao-portal">Consulte ofertas, organize o semestre e acompanhe o resultado das matrículas.</p>
        </div>
      </header>
      <section className="painel-acesso">
        {children}
      </section>
    </main>
  )
}

function Login({ entrar, aviso, abrirCadastro }) {
  const [mostrarSenha, definirMostrarSenha] = useState(false)
  const [ocupado, definirOcupado] = useState(false)
  const [erro, definirErro] = useState('')

  async function enviar(evento) {
    evento.preventDefault()
    if (ocupado) return
    const campos = new FormData(evento.currentTarget)
    const login = String(campos.get('login')).trim()
    const senha = String(campos.get('senha'))
    definirErro('')
    if (!login || !senha.trim()) {
      definirErro('Informe seu usuário e sua senha.')
      return
    }

    definirOcupado(true)
    try {
      await entrar(login, senha)
    } catch (falha) {
      definirErro(mensagem(falha))
    } finally {
      definirOcupado(false)
    }
  }

  return (
    <section className="cartao-acesso" aria-labelledby="titulo-login">
      <div>
        <h1 id="titulo-login">Entrar</h1>
        <p className="texto-secundario">Use o usuário e a senha da sua conta institucional.</p>
      </div>
      {aviso && <p className="aviso" role="status">{aviso}</p>}
      {erro && <p className="erro" role="alert">{erro}</p>}
      <form onSubmit={enviar} aria-busy={ocupado}>
        <div className="campo">
          <label htmlFor="login">Usuário</label>
          <input id="login" name="login" autoComplete="username" placeholder="Digite seu usuário" maxLength={100} required />
        </div>
        <div className="campo">
          <label htmlFor="senha">Senha</label>
          <div className="entrada-senha">
            <input id="senha" name="senha" type={mostrarSenha ? 'text' : 'password'} autoComplete="current-password"
              placeholder="Digite sua senha" maxLength={256} required />
            <button type="button" className="botao-texto" aria-controls="senha"
              onClick={() => definirMostrarSenha(!mostrarSenha)}>
              {mostrarSenha ? 'Ocultar' : 'Mostrar'}
            </button>
          </div>
        </div>
        <button className="botao-primario" type="submit" disabled={ocupado}>
          {ocupado ? 'Entrando…' : 'Entrar'}
        </button>
      </form>
      <button className="botao-secundario" onClick={abrirCadastro}>Criar uma conta</button>
    </section>
  )
}

function AreaAutenticada({ sessao, sair }) {
  const area = areas[sessao.perfil]
  const [ocupado, definirOcupado] = useState(false)
  const [erro, definirErro] = useState('')

  async function solicitarSaida() {
    definirErro('')
    definirOcupado(true)
    try {
      await sair()
    } catch (falha) {
      definirErro(mensagem(falha))
    } finally {
      definirOcupado(false)
    }
  }

  return (
    <div className="portal">
      <header className="barra-portal">
        <Marca />
        <button className="botao-secundario" onClick={solicitarSaida} disabled={ocupado}>
          {ocupado ? 'Saindo…' : 'Sair'}
        </button>
      </header>
      <main className="conteudo-portal">
        <p className="rotulo">{area.perfil}</p>
        <h1>{area.titulo}</h1>
        {erro && <p className="erro" role="alert">{erro}</p>}
        <PortalAcademico key={sessao.usuarioId} perfil={sessao.perfil} />
      </main>
    </div>
  )
}

export default function App() {
  const [sessao, definirSessao] = useState(null)
  const [validando, definirValidando] = useState(true)
  const [falhaInicial, definirFalhaInicial] = useState('')
  const [aviso, definirAviso] = useState('')
  const [tentativa, definirTentativa] = useState(0)
  const [cadastro, definirCadastro] = useState(() => window.location.pathname === '/cadastro')

  useEffect(() => {
    const controle = new AbortController()
    consultarSessao(controle.signal)
      .then((identidade) => {
        definirSessao(identidade)
        navegar(areas[identidade.perfil].caminho)
      })
      .catch((erro) => {
        if (controle.signal.aborted) return
        if (erro.status === 401) {
          if (Object.values(areas).some(({ caminho }) => caminho === window.location.pathname)) {
            definirAviso('Entre para acessar esta área.')
          }
          if (window.location.pathname !== '/cadastro') navegar('/login')
        } else {
          definirFalhaInicial(mensagem(erro))
        }
      })
      .finally(() => {
        if (!controle.signal.aborted) definirValidando(false)
      })
    return () => controle.abort()
  }, [tentativa])

  useEffect(() => {
    if (!sessao) return
    let controle
    function verificar() {
      controle?.abort()
      controle = new AbortController()
      const { signal } = controle
      consultarSessao(signal)
        .then((identidade) => {
          if (identidade.usuarioId !== sessao.usuarioId || identidade.perfil !== sessao.perfil) {
            definirSessao(identidade)
            navegar(areas[identidade.perfil].caminho)
          }
        })
        .catch((erro) => {
          if (signal.aborted || erro.status !== 401) return
          definirSessao(null)
          definirCadastro(false)
          definirAviso('Sua sessão expirou. Entre novamente para continuar.')
          navegar('/login')
        })
    }
    window.addEventListener('focus', verificar)
    window.addEventListener('matricule:sessao-expirada', verificar)
    return () => {
      controle?.abort()
      window.removeEventListener('focus', verificar)
      window.removeEventListener('matricule:sessao-expirada', verificar)
    }
  }, [sessao])

  async function entrar(login, senha) {
    const identidade = await iniciarSessao(login, senha)
    definirSessao(identidade)
    definirAviso('')
    navegar(areas[identidade.perfil].caminho)
  }

  async function sair() {
    try {
      await encerrarSessao()
    } catch (erro) {
      if (erro.status !== 401) throw erro
    }
    definirSessao(null)
    definirCadastro(false)
    definirAviso('')
    navegar('/login')
  }

  if (sessao) return <AreaAutenticada sessao={sessao} sair={sair} />

  return (
    <Acesso>
      {validando ? (
        <p className="texto-secundario" role="status">Verificando sessão…</p>
      ) : falhaInicial ? (
        <div className="cartao-acesso">
          <h1>Acesso indisponível</h1>
          <p className="erro" role="alert">{falhaInicial}</p>
          <button className="botao-primario" onClick={() => {
            definirFalhaInicial('')
            definirValidando(true)
            definirTentativa(tentativa + 1)
          }}>Tentar novamente</button>
        </div>
      ) : cadastro ? (
        <section className="cartao-acesso">
          <h1>Criar conta</h1>
          <CriarConta voltar={() => { definirCadastro(false); navegar('/login') }} concluir={() => {
            definirCadastro(false)
            definirAviso('Conta criada. Entre com seu usuário e senha.')
            navegar('/login')
          }} />
        </section>
      ) : <Login entrar={entrar} aviso={aviso} abrirCadastro={() => {
        definirCadastro(true)
        definirAviso('')
        navegar('/cadastro')
      }} />}
    </Acesso>
  )
}
