import { useEffect, useId, useState } from 'react'
import { requisitar } from './sessao.js'

export const fuso = 'America/Sao_Paulo'

const rotulos = {
  RASCUNHO: 'Rascunho', PUBLICADA: 'Publicada', ATIVA: 'Ativa', CANCELADA: 'Cancelada',
  REGISTRADA: 'Registrada', EM_ESPERA: 'Em espera', CONFIRMADA: 'Confirmada',
  CANCELADA_PELO_ALUNO: 'Cancelada pelo aluno', OFERTA_CANCELADA: 'Oferta cancelada',
  ALTERNATIVA_NAO_CONTEMPLADA: 'Alternativa não contemplada',
}

export function textoErro(erro) {
  return erro?.message === 'Failed to fetch'
    ? 'Não foi possível conectar ao portal. Tente novamente.'
    : erro?.message || 'Não foi possível concluir a operação.'
}

export function useConsulta(caminho, aceitarAusencia = false, manterDados = false) {
  const [consulta, definirConsulta] = useState({})
  const [versao, definirVersao] = useState(0)

  useEffect(() => {
    if (!caminho) return
    const controle = new AbortController()
    requisitar(caminho, { signal: controle.signal })
      .then(dados => {
        if (!controle.signal.aborted) definirConsulta({ caminho, versao, dados })
      })
      .catch(erro => {
        if (controle.signal.aborted) return
        definirConsulta(aceitarAusencia && erro.status === 404 && erro.codigo === 'RECURSO_INDISPONIVEL'
          ? { caminho, versao, dados: null }
          : { caminho, versao, erro })
      })
    return () => controle.abort()
  }, [caminho, aceitarAusencia, versao])

  const atual = consulta.caminho === caminho && consulta.versao === versao
  return {
    dados: atual || (manterDados && consulta.caminho === caminho) ? consulta.dados : undefined,
    erro: atual ? consulta.erro : undefined,
    carregando: Boolean(caminho && !atual),
    atualizar: () => definirVersao(valor => valor + 1),
  }
}

export function useOperacao() {
  const [erro, definirErro] = useState('')
  const [aviso, definirAviso] = useState('')
  const [ocupado, definirOcupado] = useState(false)

  async function executar(acao, mensagem) {
    if (ocupado) return
    definirOcupado(true)
    definirErro('')
    definirAviso('')
    try {
      await acao()
      definirAviso(mensagem)
    } catch (falha) {
      definirErro(textoErro(falha))
    } finally {
      definirOcupado(false)
    }
  }
  return { erro, aviso, ocupado, executar }
}

export function Retorno({ operacao }) {
  return <>
    {operacao.erro && <p className="erro" role="alert">{operacao.erro}</p>}
    {operacao.aviso && <p className="sucesso-academico" role="status">{operacao.aviso}</p>}
  </>
}

export function Consulta({ consulta, children }) {
  if (consulta.carregando && consulta.dados === undefined) return <p className="texto-secundario" role="status">Carregando…</p>
  if (consulta.erro) return (
    <div className="acoes-academicas">
      <p className="erro" role="alert">{textoErro(consulta.erro)}</p>
      <button className="botao-secundario" onClick={consulta.atualizar}>Tentar novamente</button>
    </div>
  )
  if (consulta.dados === undefined) return null
  return children(consulta.dados)
}

export function Status({ situacao }) {
  return <span className="status-academico" data-situacao={situacao}>{rotulos[situacao] ?? situacao}</span>
}

export function Tabela({ colunas, linhas, vazio }) {
  if (!linhas.length) return <p className="vazio-academico">{vazio}</p>
  return (
    <div className="tabela-academica">
      <table>
        <thead><tr>{colunas.map(coluna => <th key={coluna} scope="col">{coluna}</th>)}</tr></thead>
        <tbody>{linhas.map(({ id, celulas }) => (
          <tr key={id}>{celulas.map((celula, i) => (
            <td key={colunas[i]}>
              <span className="rotulo-celula" aria-hidden="true">{colunas[i]}</span>
              <div className="valor-celula">{celula}</div>
            </td>
          ))}</tr>
        ))}</tbody>
      </table>
    </div>
  )
}

export function Busca({ rotulo, termo, alterar }) {
  return <label className="campo busca-academica">
    <span>{rotulo}</span>
    <input type="search" value={termo} onChange={e => alterar(e.target.value)} />
  </label>
}

export function corresponde(termo, ...valores) {
  const normalizar = texto => texto.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLocaleLowerCase('pt-BR')
  return normalizar(valores.join(' ')).includes(normalizar(termo.trim()))
}

export function Seletor({ rotulo, valor, alterar, opcoes, required = false }) {
  const id = useId()
  return (
    <div className="campo">
      <label htmlFor={id}>{rotulo}</label>
      <select id={id} value={valor} onChange={e => alterar(e.target.value)} required={required}>
        <option value="">Selecione</option>
        {opcoes.map(({ id, texto }) => <option key={id} value={id}>{texto}</option>)}
      </select>
    </div>
  )
}

export function dataFormatada(valor) {
  return new Intl.DateTimeFormat('pt-BR', {
    dateStyle: 'short', timeStyle: 'short', timeZone: fuso,
  }).format(new Date(valor))
}

export function situacaoPeriodo(semestre, agora = Date.now()) {
  if (semestre.consolidadoEm) return 'Consolidado'
  const periodo = semestre.periodoMatricula
  if (!periodo) return 'Sem período definido'
  if (agora < Date.parse(periodo.inicio)) return 'Agendado'
  return agora < Date.parse(periodo.fim) ? 'Aberto' : 'Aguardando fechamento'
}

export function SemestreResumo({ semestre, agora }) {
  const periodo = semestre.periodoMatricula
  return (
    <div className="resumo-periodo">
      <Status situacao={situacaoPeriodo(semestre, agora)} />
      {periodo && <p>{dataFormatada(periodo.inicio)} até {dataFormatada(periodo.fim)} · horário de Brasília</p>}
    </div>
  )
}
