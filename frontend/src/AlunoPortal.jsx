import { useState } from 'react'
import { requisitarComCsrf } from './sessao.js'
import { Busca, Consulta, Retorno, SemestreResumo, Status, Tabela, corresponde, situacaoPeriodo, useConsulta, useOperacao } from './uiAcademica.jsx'

const primeira = 'PRIMEIRA_OPCAO'
const alternativa = 'ALTERNATIVA'
const vigentes = ['REGISTRADA', 'EM_ESPERA', 'CONFIRMADA']

function nomeCategoria(categoria) {
  return categoria === primeira ? 'Primeira opção' : 'Alternativa'
}

export default function AlunoPortal({ semestre, agora }) {
  const base = '/api/aluno/semestres/' + semestre.id
  const ofertas = useConsulta(base + '/ofertas')
  const inscricao = useConsulta(base + '/inscricao', true)
  const operacao = useOperacao()
  const [pagina, definirPagina] = useState('ofertas')
  const [escolhas, definirEscolhas] = useState([])
  const [revisando, definirRevisando] = useState(false)
  const [cancelando, definirCancelando] = useState(null)
  const [busca, definirBusca] = useState('')
  const aberta = situacaoPeriodo(semestre, agora) === 'Aberto'

  const catalogo = ofertas.dados ?? []
  const matriculas = inscricao.dados?.matriculas ?? []
  const registros = matriculas.filter(item => vigentes.includes(item.situacao))
  const disciplinas = new Set(registros.map(item => catalogo.find(oferta => oferta.id === item.ofertaId)?.disciplinaId))

  function total(categoria) {
    return registros.filter(item => item.categoria === categoria).length
      + escolhas.filter(item => item.categoria === categoria).length
  }

  function escolher(oferta, categoria) {
    definirEscolhas(lista => [...lista, { oferta, categoria }])
  }

  function mover(id, direcao) {
    definirEscolhas(lista => {
      const novas = [...lista]
      const indices = novas.flatMap((item, i) => item.categoria === alternativa ? [i] : [])
      const posicao = indices.findIndex(i => novas[i].oferta.id === id)
      const atual = indices[posicao]
      const destino = indices[posicao + direcao]
      if (destino === undefined) return lista
      const movida = novas[atual]
      novas[atual] = novas[destino]
      novas[destino] = movida
      return novas
    })
  }

  function atualizar() {
    ofertas.atualizar()
    inscricao.atualizar()
  }

  function registrar() {
    operacao.executar(async () => {
      const ids = categoria => escolhas.filter(item => item.categoria === categoria).map(item => item.oferta.id)
      await requisitarComCsrf('POST', base + '/inscricao', { primeirasOpcoes: ids(primeira), alternativas: ids(alternativa) })
      definirEscolhas([])
      definirRevisando(false)
      definirPagina('matriculas')
      atualizar()
    }, 'Inscrição registrada.')
  }

  function cancelar() {
    operacao.executar(async () => {
      await requisitarComCsrf('DELETE', base + '/inscricao/matriculas/' + cancelando.id)
      definirCancelando(null)
      atualizar()
    }, 'Matrícula cancelada.')
  }

  return (
    <section className="quadro-academico">
      <SemestreResumo semestre={semestre} agora={agora} />
      <nav className="abas-academicas" aria-label="Área do aluno">
        {[['ofertas', 'Catálogo'], ['escolhas', 'Minhas escolhas'], ['matriculas', 'Minhas matrículas']].map(([id, rotulo]) =>
          <button key={id} aria-pressed={pagina === id} onClick={() => { definirPagina(id); definirCancelando(null) }}>{rotulo}</button>)}
      </nav>
      <Retorno operacao={operacao} />
      {pagina === 'ofertas' && <Consulta consulta={inscricao}>{() => (
        <Consulta consulta={ofertas}>{lista => (
          <>
            <div className="cabecalho-academico">
              <h2>Ofertas do semestre</h2>
              <button className="botao-secundario" onClick={() => definirPagina('escolhas')}>Ver escolhas ({escolhas.length})</button>
            </div>
            <Busca rotulo="Buscar disciplina" termo={busca} alterar={definirBusca} />
            <Tabela colunas={['Disciplina', 'Turma', 'Professor', 'Vagas', 'Escolher']}
              vazio={busca ? 'Nenhuma oferta corresponde à busca.' : 'Nenhuma oferta publicada para o seu curso.'}
              linhas={lista.filter(oferta => corresponde(busca, oferta.nomeDisciplina, oferta.codigoDisciplina, oferta.professorNome)).map(oferta => {
                const selecionada = escolhas.some(item => item.oferta.disciplinaId === oferta.disciplinaId)
                  || disciplinas.has(oferta.disciplinaId)
                return { id: oferta.id, celulas: [
                  oferta.nomeDisciplina, oferta.turma, oferta.professorNome, oferta.vagasDisponiveis,
                  selecionada ? 'Já selecionada' : aberta && oferta.situacao === 'PUBLICADA' ? (
                    <div className="acoes-academicas">
                      <button className="botao-secundario" disabled={!oferta.vagasDisponiveis || total(primeira) >= 4}
                        onClick={() => escolher(oferta, primeira)}>Primeira opção</button>
                      <button className="botao-secundario" disabled={total(alternativa) >= 2}
                        onClick={() => escolher(oferta, alternativa)}>Alternativa</button>
                    </div>
                  ) : <Status situacao={oferta.situacao} />,
                ] }
              })} />
          </>
        )}</Consulta>
      )}</Consulta>}
      {pagina === 'escolhas' && <>
        <div className="cabecalho-academico">
          <div><h2>{revisando ? 'Revisar inscrição' : 'Minhas escolhas'}</h2>
            <p className="texto-secundario">{total(primeira)} de 4 primeiras opções · {total(alternativa)} de 2 alternativas</p></div>
          <button className="botao-secundario" onClick={() => definirPagina('ofertas')}>Voltar ao catálogo</button>
        </div>
        <Tabela colunas={['Disciplina', 'Categoria', 'Ações']} vazio="Nenhuma disciplina selecionada."
          linhas={escolhas.map(({ oferta, categoria }) => ({ id: oferta.id, celulas: [
            oferta.nomeDisciplina + ' · ' + oferta.turma, nomeCategoria(categoria),
            revisando ? '—' : <div className="acoes-academicas">
              {categoria === alternativa && <>
                <button className="botao-secundario" aria-label={'Subir ' + oferta.nomeDisciplina}
                  onClick={() => mover(oferta.id, -1)}>↑</button>
                <button className="botao-secundario" aria-label={'Descer ' + oferta.nomeDisciplina}
                  onClick={() => mover(oferta.id, 1)}>↓</button>
              </>}
              <button className="botao-secundario"
                onClick={() => definirEscolhas(lista => lista.filter(item => item.oferta.id !== oferta.id))}>Remover</button>
            </div>,
          ] }))} />
        {escolhas.length > 0 && <div className="acoes-academicas">
          {revisando && <button className="botao-secundario" disabled={operacao.ocupado}
            onClick={() => definirRevisando(false)}>Editar escolhas</button>}
          <button className="botao-primario" disabled={!aberta || operacao.ocupado || total(primeira) === 0}
            onClick={revisando ? registrar : () => definirRevisando(true)}>
            {revisando ? 'Confirmar inscrição' : 'Revisar inscrição'}
          </button>
        </div>}
      </>}
      {pagina === 'matriculas' && <>
        <div className="cabecalho-academico">
          <h2>Minhas matrículas</h2>
          <button className="botao-secundario" onClick={atualizar}>Atualizar matrículas</button>
        </div>
        <Consulta consulta={inscricao}>{() => (
          <Tabela colunas={['Disciplina', 'Categoria', 'Situação', 'Ação']} vazio="Você ainda não tem uma inscrição neste semestre."
            linhas={matriculas.map(item => ({ id: item.id, celulas: [
              item.nomeDisciplina + (item.turma ? ' · ' + item.turma : ''), nomeCategoria(item.categoria),
              <Status situacao={item.situacao} />,
              aberta && vigentes.includes(item.situacao)
                ? <button className="botao-secundario" onClick={() => definirCancelando(item)}>Cancelar</button> : '—',
            ] }))} />
        )}</Consulta>
        {cancelando && <div className="confirmacao-academica">
          <h3>Cancelar {cancelando.nomeDisciplina}?</h3>
          <div className="acoes-academicas">
            <button className="botao-secundario" disabled={operacao.ocupado} onClick={() => definirCancelando(null)}>Manter</button>
            <button className="botao-primario" disabled={!aberta || operacao.ocupado} onClick={cancelar}>Confirmar cancelamento</button>
          </div>
        </div>}
      </>}
    </section>
  )
}
