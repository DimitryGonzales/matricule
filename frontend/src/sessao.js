export class ErroApi extends Error {
  constructor(status, detalhe) {
    super(detalhe)
    this.status = status
  }
}

async function requisitar(caminho, opcoes) {
  const resposta = await fetch(caminho, { credentials: 'same-origin', ...opcoes })
  if (!resposta.ok) {
    const problema = await resposta.json().catch(() => null)
    throw new ErroApi(resposta.status, problema?.detail || 'Não foi possível concluir a solicitação.')
  }
  return resposta.status === 204 ? null : resposta.json()
}

async function requisitarComCsrf(metodo, corpo) {
  const { headerName, token } = await requisitar('/api/csrf')
  return requisitar('/api/sessao', {
    method: metodo,
    headers: {
      [headerName]: token,
      ...(corpo ? { 'Content-Type': 'application/json' } : {}),
    },
    body: corpo ? JSON.stringify(corpo) : undefined,
  })
}

export function consultarSessao(signal) {
  return requisitar('/api/sessao', { signal })
}

export function iniciarSessao(login, senha) {
  return requisitarComCsrf('POST', { login, senha })
}

export function encerrarSessao() {
  return requisitarComCsrf('DELETE')
}
