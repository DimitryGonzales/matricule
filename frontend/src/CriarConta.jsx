import { useState } from 'react'
import { requisitarComCsrf } from './sessao.js'
import { Retorno, useOperacao } from './uiAcademica.jsx'

export default function CriarConta({ secretaria = false, concluir, voltar }) {
  const operacao = useOperacao()
  const [perfil, definirPerfil] = useState('ALUNO')

  function enviar(evento) {
    evento.preventDefault()
    const formulario = evento.currentTarget
    const dados = new FormData(formulario)
    const login = String(dados.get('login')).trim()
    const senha = String(dados.get('senha'))
    operacao.executar(async () => {
      if (senha !== dados.get('confirmacao')) throw new Error('As senhas devem ser iguais.')
      const caminho = secretaria ? '/api/secretaria/contas' : '/api/cadastro'
      const conta = await requisitarComCsrf('POST', caminho, { login, senha, perfil })
      formulario.reset()
      concluir?.(conta)
    }, 'Conta criada.')
  }

  return (
    <form onSubmit={enviar} aria-busy={operacao.ocupado}>
      <Retorno operacao={operacao} />
      <label className="campo"><span>Usuário</span><input name="login" autoComplete="username" maxLength={100} required /></label>
      <label className="campo"><span>Perfil</span>
        <select name="perfil" value={perfil} onChange={e => definirPerfil(e.target.value)} disabled={operacao.ocupado}>
          <option value="ALUNO">Aluno</option>
          <option value="PROFESSOR">Professor</option>
          <option value="SECRETARIA">Secretaria</option>
        </select>
      </label>
      <label className="campo"><span>Senha</span>
        <input type="password" name="senha" autoComplete="new-password" minLength={12} maxLength={256} required />
      </label>
      <label className="campo"><span>Confirmar senha</span>
        <input type="password" name="confirmacao" autoComplete="new-password" minLength={12} maxLength={256} required />
      </label>
      <button className="botao-primario" disabled={operacao.ocupado}>Criar conta</button>
      {voltar && <button type="button" className="botao-secundario" disabled={operacao.ocupado} onClick={voltar}>
        Voltar ao login
      </button>}
    </form>
  )
}
