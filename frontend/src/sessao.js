export class ErroApi extends Error {
  constructor(status, detalhe, codigo) {
    super(detalhe)
    this.status = status
    this.codigo = codigo
  }
}

export async function requisitar(caminho, opcoes) {
  const resposta = await fetch(caminho, { credentials: 'same-origin', ...opcoes })
  if (!resposta.ok) {
    const problema = await resposta.json().catch(() => null)
    if (resposta.status === 401 && caminho !== '/api/sessao') {
      window.dispatchEvent(new Event('matricule:sessao-expirada'))
    }
    throw new ErroApi(resposta.status, problema?.detail || 'Não foi possível concluir a solicitação.', problema?.codigo)
  }
  return resposta.status === 204 ? null : resposta.json()
}

export async function requisitarComCsrf(metodo, caminho, corpo) {
  const { headerName, token } = await requisitar('/api/csrf')
  return requisitar(caminho, {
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
  return requisitarComCsrf('POST', '/api/sessao', { login, senha })
}

export function encerrarSessao() {
  return requisitarComCsrf('DELETE', '/api/sessao')
}
