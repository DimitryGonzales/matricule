import { useState } from 'react'
import CriarConta from './CriarConta.jsx'
import { requisitarComCsrf } from './sessao.js'
import {
  Consulta, Retorno, Seletor, SemestreResumo, Status, Tabela, dataFormatada, fuso, situacaoPeriodo, useConsulta, useOperacao,
} from './uiAcademica.jsx'

const base = '/api/secretaria'
const registros = {
  cursos: { titulo: 'Cursos', singular: 'curso', campos: [
    ['nome', 'Nome'], ['creditos', 'Créditos', 'numero'], ['disciplinaIds', 'Disciplinas', 'lista'],
  ] },
  disciplinas: { titulo: 'Disciplinas', singular: 'disciplina', campos: [['codigo', 'Código'], ['nome', 'Nome']] },
  alunos: { titulo: 'Alunos', singular: 'aluno', campos: [
    ['nome', 'Nome'], ['registroAcademico', 'Matrícula acadêmica'],
    ['cursoId', 'Curso', 'selecao'], ['usuarioId', 'Conta', 'selecao'],
  ] },
  professores: { titulo: 'Professores', singular: 'professor', campos: [
    ['nome', 'Nome'], ['identificador', 'Identificador'], ['usuarioId', 'Conta', 'selecao'],
  ] },
  semestres: { titulo: 'Semestres', singular: 'semestre', campos: [['codigo', 'Código do semestre']] },
}

function Disciplinas({ opcoes, valor, alterar }) {
  return (
    <fieldset className="lista-escolhas">
      <legend>Disciplinas</legend>
      {opcoes.length ? opcoes.map(item => (
        <label key={item.id}>
          <input type="checkbox" checked={valor.includes(item.id)} onChange={e => alterar(e.target.checked
            ? [...valor, item.id] : valor.filter(id => id !== item.id))} />
          <span>{item.codigo} · {item.nome}</span>
        </label>
      )) : <p className="texto-secundario">Nenhuma disciplina disponível.</p>}
    </fieldset>
  )
}

function FormularioCadastro({ recurso, registro, dependencias, salvar, cancelar }) {
  const definicao = registros[recurso]
  const operacao = useOperacao()
  const [valores, definirValores] = useState(registro)
  const alterar = (campo, valor) => definirValores(atual => ({ ...atual, [campo]: valor }))

  function enviar(evento) {
    evento.preventDefault()
    const corpo = Object.fromEntries(definicao.campos.map(([campo, , tipo]) => [
      campo, tipo === 'numero' ? Number(valores[campo]) : valores[campo] ?? (tipo === 'lista' ? [] : ''),
    ]))
    operacao.executar(async () => {
      const salvo = await requisitarComCsrf(registro.id ? 'PUT' : 'POST',
        base + '/' + recurso + (registro.id ? '/' + registro.id : ''), corpo)
      salvar(salvo)
    }, 'Cadastro salvo.')
  }

  return (
    <form className="formulario-academico" onSubmit={enviar}>
      <h3>{registro.id ? 'Editar' : 'Adicionar'} {definicao.singular}</h3>
      <Retorno operacao={operacao} />
      <div className="campos-academicos">
        {definicao.campos.map(([campo, rotulo, tipo]) => {
          if (tipo === 'lista') {
            return <Disciplinas key={campo} opcoes={dependencias.disciplinas} valor={valores[campo] ?? []}
              alterar={valor => alterar(campo, valor)} />
          }
          if (tipo === 'selecao') {
            return <Seletor key={campo} rotulo={rotulo} valor={valores[campo] ?? ''} required
              alterar={valor => alterar(campo, valor)} opcoes={dependencias[campo]} />
          }
          return (
            <label key={campo} className="campo">
              <span>{rotulo}</span>
              <input value={valores[campo] ?? ''} type={tipo === 'numero' ? 'number' : 'text'}
                min={tipo === 'numero' ? 0 : undefined} maxLength={160} required
                onChange={e => alterar(campo, e.target.value)} />
            </label>
          )
        })}
      </div>
      <div className="acoes-academicas">
        <button className="botao-primario" disabled={operacao.ocupado}>Salvar cadastro</button>
        <button type="button" className="botao-secundario" disabled={operacao.ocupado} onClick={cancelar}>Cancelar</button>
      </div>
    </form>
  )
}

function Cadastros({ recurso, agora, atualizarSemestres }) {
  const definicao = registros[recurso]
  const lista = useConsulta(base + '/' + recurso)
  const disciplinas = useConsulta(recurso === 'cursos' ? base + '/disciplinas' : null)
  const cursos = useConsulta(recurso === 'alunos' ? base + '/cursos' : null)
  const perfilConta = recurso === 'alunos' ? 'ALUNO' : recurso === 'professores' ? 'PROFESSOR' : ''
  const contas = useConsulta(perfilConta ? base + '/contas?perfil=' + perfilConta : null)
  const [editando, definirEditando] = useState(null)
  const [aviso, definirAviso] = useState('')
  const dependencias = {
    disciplinas: disciplinas.dados ?? [],
    cursoId: (cursos.dados ?? []).map(curso => ({ id: curso.id, texto: curso.nome })),
    usuarioId: (contas.dados ?? []).map(conta => ({ id: conta.id, texto: conta.login })),
  }
  const falha = [disciplinas, cursos, contas].find(item => item.erro || item.carregando)

  function mostrar(registro) {
    definirAviso('')
    definirEditando(registro)
  }

  function salvar() {
    definirEditando(null)
    definirAviso('Cadastro salvo.')
    lista.atualizar()
    if (recurso === 'semestres') atualizarSemestres()
  }

  function valor(item, campo, tipo) {
    if (tipo === 'lista') return item[campo].map(id => dependencias.disciplinas.find(d => d.id === id)?.codigo ?? id).join(', ')
    if (tipo === 'selecao') return dependencias[campo].find(opcao => opcao.id === item[campo])?.texto ?? '—'
    return item[campo]
  }

  return (
    <section className="quadro-academico">
      <div className="cabecalho-academico">
        <h2>{definicao.titulo}</h2>
        <button className="botao-primario" disabled={Boolean(falha)} onClick={() => mostrar({})}>
          Adicionar {definicao.singular}
        </button>
      </div>
      {falha && <Consulta consulta={falha}>{() => null}</Consulta>}
      {aviso && <p className="sucesso-academico" role="status">{aviso}</p>}
      {editando && <FormularioCadastro key={editando.id ?? 'novo'} recurso={recurso} registro={editando}
        dependencias={dependencias} salvar={salvar} cancelar={() => definirEditando(null)} />}
      <Consulta consulta={lista}>{items => (
        <Tabela colunas={[...definicao.campos.map(([, rotulo]) => rotulo), ...(recurso === 'semestres' ? ['Período'] : []), 'Ação']}
          vazio="Nenhum cadastro encontrado."
          linhas={items.map(item => ({ id: item.id, celulas: [
            ...definicao.campos.map(([campo, , tipo]) => valor(item, campo, tipo)),
            ...(recurso === 'semestres' ? [<SemestreResumo semestre={item} agora={agora} />] : []),
            <button className="botao-secundario" disabled={Boolean(falha)} onClick={() => mostrar(item)}>Editar</button>,
          ] }))} />
      )}</Consulta>
    </section>
  )
}

function FormularioOferta({ curriculo, disciplinas, professores, oferta, cancelar, salvar }) {
  const [disciplinaId, definirDisciplina] = useState(oferta.disciplinaId ?? '')
  const [professorId, definirProfessor] = useState(oferta.professorId ?? '')
  const [turma, definirTurma] = useState(oferta.turma ?? '')
  const operacao = useOperacao()

  function enviar(evento) {
    evento.preventDefault()
    const caminho = base + '/curriculos/' + curriculo.id + '/ofertas' + (oferta.id ? '/' + oferta.id : '')
    operacao.executar(async () => {
      await requisitarComCsrf(oferta.id ? 'PUT' : 'POST', caminho, { disciplinaId, professorId: professorId || null, turma })
      salvar()
    }, 'Oferta salva.')
  }

  return (
    <form className="formulario-academico" onSubmit={enviar}>
      <h3>{oferta.id ? 'Editar oferta' : 'Adicionar oferta'}</h3>
      <Retorno operacao={operacao} />
      <div className="campos-academicos">
        <Seletor rotulo="Disciplina" valor={disciplinaId} alterar={definirDisciplina} required
          opcoes={disciplinas.map(item => ({ id: item.id, texto: item.nome }))} />
        <Seletor rotulo="Professor" valor={professorId} alterar={definirProfessor}
          opcoes={professores.map(item => ({ id: item.id, texto: item.nome }))} />
        <label className="campo"><span>Turma</span><input value={turma} required maxLength={160}
          onChange={e => definirTurma(e.target.value)} /></label>
      </div>
      <div className="acoes-academicas">
        <button className="botao-primario" disabled={operacao.ocupado}>Salvar oferta</button>
        <button type="button" className="botao-secundario" disabled={operacao.ocupado} onClick={cancelar}>Cancelar</button>
      </div>
    </form>
  )
}

function EdicaoCurriculo({ semestre, curso, disciplinas, professores, encerrado }) {
  const caminho = base + '/semestres/' + semestre.id + '/curriculos'
  const consulta = useConsulta(caminho + '?cursoId=' + encodeURIComponent(curso.id), true)
  const operacao = useOperacao()
  const [selecionadas, definirSelecionadas] = useState(null)
  const [editando, definirEditando] = useState(null)
  const disponiveis = disciplinas.filter(item => curso.disciplinaIds.includes(item.id))
  const [aviso, definirAviso] = useState('')

  return (
    <Consulta consulta={consulta}>{dados => {
      const curriculo = dados?.curriculo
      const ofertas = dados?.ofertas ?? []
      const ids = selecionadas ?? curriculo?.disciplinaIds ?? []
      return <>
        <Retorno operacao={operacao} />
        {aviso && <p className="sucesso-academico" role="status">{aviso}</p>}
        <form className="formulario-academico" onSubmit={e => {
          e.preventDefault()
          definirAviso('')
          operacao.executar(async () => {
            await requisitarComCsrf('PUT', caminho + '/' + curso.id, { disciplinaIds: ids })
            definirSelecionadas(null)
            consulta.atualizar()
          }, 'Currículo salvo.')
        }}>
          <h3>Disciplinas do currículo</h3>
          <Disciplinas opcoes={disponiveis} valor={ids} alterar={definirSelecionadas} />
          <button className="botao-secundario" disabled={operacao.ocupado || encerrado}>Salvar currículo</button>
        </form>
        {curriculo && <>
          <div className="cabecalho-academico">
            <h3>Ofertas do currículo</h3>
            <div className="acoes-academicas">
              <button className="botao-secundario" disabled={encerrado || !curriculo.disciplinaIds.length}
                onClick={() => { definirAviso(''); definirEditando({}) }}>Adicionar oferta</button>
              <button className="botao-primario"
                disabled={encerrado || operacao.ocupado || !ofertas.some(oferta => oferta.situacao === 'RASCUNHO')}
                onClick={() => operacao.executar(async () => {
                  await requisitarComCsrf('POST', base + '/curriculos/' + curriculo.id + '/publicacao')
                  definirEditando(null)
                  consulta.atualizar()
                }, 'Ofertas publicadas.')}>Publicar ofertas</button>
            </div>
          </div>
          {editando && <FormularioOferta key={editando.id ?? 'nova'} curriculo={curriculo}
            disciplinas={disciplinas.filter(item => curriculo.disciplinaIds.includes(item.id))}
            professores={professores} oferta={editando} cancelar={() => definirEditando(null)}
            salvar={() => { definirEditando(null); definirAviso('Oferta salva.'); consulta.atualizar() }} />}
          <Tabela colunas={['Disciplina', 'Turma', 'Professor', 'Matriculados', 'Situação', 'Ação']}
            vazio="Nenhuma oferta cadastrada."
            linhas={ofertas.map(oferta => ({ id: oferta.id, celulas: [
              oferta.nomeDisciplina, oferta.turma, oferta.professorNome ?? 'Atribuição pendente',
              oferta.totalMatriculados, <Status situacao={oferta.situacao} />,
              !encerrado && oferta.situacao === 'RASCUNHO'
                ? <button className="botao-secundario" onClick={() => definirEditando(oferta)}>Editar</button> : '—',
            ] }))} />
        </>}
      </>
    }}</Consulta>
  )
}

function Curriculo({ semestre, agora }) {
  const cursos = useConsulta(base + '/cursos')
  const disciplinas = useConsulta(base + '/disciplinas')
  const professores = useConsulta(base + '/professores')
  const [cursoId, definirCurso] = useState('')
  const curso = cursos.dados?.find(item => item.id === cursoId)
  const estado = situacaoPeriodo(semestre, agora)

  return (
    <section className="quadro-academico">
      <h2>Currículo e ofertas</h2>
      <SemestreResumo semestre={semestre} agora={agora} />
      <Consulta consulta={cursos}>{lista => <Seletor rotulo="Curso" valor={cursoId} alterar={definirCurso}
        opcoes={lista.map(item => ({ id: item.id, texto: item.nome }))} />}</Consulta>
      {curso && <Consulta consulta={disciplinas}>{itens => <Consulta consulta={professores}>{docentes => (
        <EdicaoCurriculo key={semestre.id + ':' + curso.id} semestre={semestre} curso={curso} disciplinas={itens}
          professores={docentes} encerrado={estado === 'Consolidado' || estado === 'Aguardando fechamento'} />
      )}</Consulta>}</Consulta>}
    </section>
  )
}

function dataLocal(valor) {
  if (!valor) return ''
  return new Intl.DateTimeFormat('sv-SE', {
    dateStyle: 'short', timeStyle: 'short', timeZone: fuso,
  }).format(new Date(valor)).replace(' ', 'T')
}

function instante(valor) {
  const partes = new Intl.DateTimeFormat('en-US', { timeZone: fuso, timeZoneName: 'longOffset' })
    .formatToParts(new Date(valor + 'Z'))
  const deslocamento = partes.find(item => item.type === 'timeZoneName').value.replace('GMT', '')
  return new Date(valor + (deslocamento || 'Z')).toISOString()
}

function Periodo({ semestre, agora, atualizar }) {
  const [inicio, definirInicio] = useState(dataLocal(semestre.periodoMatricula?.inicio))
  const [fim, definirFim] = useState(dataLocal(semestre.periodoMatricula?.fim))
  const operacao = useOperacao()
  const estado = situacaoPeriodo(semestre, agora)

  return (
    <section className="quadro-academico">
      <h2>Período de matrícula</h2>
      <SemestreResumo semestre={semestre} agora={agora} />
      <Retorno operacao={operacao} />
      <form className="formulario-academico" onSubmit={e => {
        e.preventDefault()
        operacao.executar(async () => {
          await requisitarComCsrf('PUT', base + '/semestres/' + semestre.id + '/periodo',
            { inicio: instante(inicio), fim: instante(fim) })
          atualizar()
        }, 'Período salvo.')
      }}>
        <p className="texto-secundario">Horário de Brasília</p>
        <div className="campos-academicos">
          <label className="campo"><span>Início</span><input type="datetime-local" value={inicio} required
            onChange={e => definirInicio(e.target.value)} /></label>
          <label className="campo"><span>Fim</span><input type="datetime-local" value={fim} required
            onChange={e => definirFim(e.target.value)} /></label>
        </div>
        <button className="botao-primario"
          disabled={operacao.ocupado || estado === 'Consolidado' || estado === 'Aguardando fechamento'}>Salvar período</button>
      </form>
    </section>
  )
}

function Resultado({ semestre, agora, atualizar }) {
  const operacao = useOperacao()
  const caminho = base + '/semestres/' + semestre.id
  const resultado = useConsulta(caminho + '/resultado')
  const podeFechar = situacaoPeriodo(semestre, agora) === 'Aguardando fechamento'

  return (
    <section className="quadro-academico">
      <div className="cabecalho-academico">
        <div><h2>Resultado do fechamento</h2>
          {semestre.consolidadoEm && <p className="texto-secundario">Consolidado em {dataFormatada(semestre.consolidadoEm)}</p>}</div>
        <div className="acoes-academicas">
          <button className="botao-secundario" onClick={() => { resultado.atualizar(); atualizar() }}>Atualizar resultado</button>
          {podeFechar && <button className="botao-primario" disabled={operacao.ocupado}
            onClick={() => operacao.executar(async () => {
              await requisitarComCsrf('POST', caminho + '/fechamento')
              resultado.atualizar()
              atualizar()
            }, 'Resultado consolidado.')}>Processar fechamento</button>}
        </div>
      </div>
      <SemestreResumo semestre={semestre} agora={agora} />
      <Retorno operacao={operacao} />
      {resultado.erro?.codigo === 'FECHAMENTO_PENDENTE' ? <p className="aviso">O resultado fica disponível após o fechamento.</p>
        : <Consulta consulta={resultado}>{lista => (
          <Tabela colunas={['Disciplina', 'Turma', 'Professor', 'Matriculados', 'Resultado']} vazio="Nenhuma oferta publicada."
            linhas={lista.map(item => ({ id: item.id, celulas: [
              item.nomeDisciplina, item.turma, item.professorNome, item.totalMatriculados, <Status situacao={item.situacao} />,
            ] }))} />
        )}</Consulta>}
    </section>
  )
}

export default function SecretariaPortal({ semestre, agora, atualizarSemestres }) {
  const [pagina, definirPagina] = useState('semestres')
  const abas = [
    ['semestres', 'Semestres'], ['curriculo', 'Currículo e ofertas'], ['periodo', 'Período de matrícula'],
    ['resultado', 'Resultado'], ['cursos', 'Cursos'], ['disciplinas', 'Disciplinas'],
    ['professores', 'Professores'], ['alunos', 'Alunos'], ['contas', 'Contas'],
  ]

  return (
    <div className="painel-secretaria">
      <nav className="abas-academicas" aria-label="Área da secretaria">
        {abas.map(([id, rotulo]) => <button key={id} aria-pressed={pagina === id}
          onClick={() => definirPagina(id)}>{rotulo}</button>)}
      </nav>
      {pagina === 'contas' ? <section className="quadro-academico">
        <h2>Criar conta</h2>
        <CriarConta secretaria />
      </section> : registros[pagina] ? <Cadastros key={pagina} recurso={pagina} agora={agora} atualizarSemestres={atualizarSemestres} />
        : !semestre ? <p className="vazio-academico">Cadastre um semestre para organizar as ofertas.</p>
          : pagina === 'curriculo' ? <Curriculo key={semestre.id} semestre={semestre} agora={agora} />
            : pagina === 'periodo' ? <Periodo key={semestre.id} semestre={semestre} agora={agora} atualizar={atualizarSemestres} />
              : <Resultado key={semestre.id} semestre={semestre} agora={agora} atualizar={atualizarSemestres} />}
    </div>
  )
}
