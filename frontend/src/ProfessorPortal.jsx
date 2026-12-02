import { useState } from 'react'
import { Busca, Consulta, SemestreResumo, Status, Tabela, corresponde, useConsulta } from './uiAcademica.jsx'

export default function ProfessorPortal({ semestre, agora }) {
  const [selecionada, definirSelecionada] = useState(null)
  const [busca, definirBusca] = useState('')
  const turmas = useConsulta('/api/professor/semestres/' + semestre.id + '/turmas')
  const inscritos = useConsulta(selecionada && '/api/professor/turmas/' + selecionada.id + '/inscritos')

  return (
    <section className="quadro-academico">
      <SemestreResumo semestre={semestre} agora={agora} />
      {selecionada ? <>
        <div className="cabecalho-academico">
          <div><h2>{selecionada.nomeDisciplina}</h2><p className="texto-secundario">Turma {selecionada.turma} · {semestre.codigo}</p></div>
          <button className="botao-secundario" onClick={() => definirSelecionada(null)}>Voltar às turmas</button>
        </div>
        <Busca rotulo="Buscar aluno" termo={busca} alterar={definirBusca} />
        <Consulta consulta={inscritos}>{lista => (
          <Tabela colunas={['Aluno', 'Matrícula acadêmica']}
            vazio={busca ? 'Nenhum aluno corresponde à busca.' : 'Nenhum aluno matriculado nesta turma.'}
            linhas={lista.filter(aluno => corresponde(busca, aluno.nome, aluno.registroAcademico))
              .map(aluno => ({ id: aluno.alunoId, celulas: [aluno.nome, aluno.registroAcademico] }))} />
        )}</Consulta>
      </> : <>
        <h2>Minhas turmas</h2>
        <Consulta consulta={turmas}>{lista => (
          <Tabela colunas={['Disciplina', 'Turma', 'Inscritos', 'Situação', 'Ação']} vazio="Nenhuma turma atribuída neste semestre."
            linhas={lista.map(turma => ({ id: turma.id, celulas: [
              turma.nomeDisciplina, turma.turma, turma.totalMatriculados, <Status situacao={turma.situacao} />,
              turma.situacao === 'CANCELADA' ? '—' : <button className="botao-secundario" onClick={() => {
                definirBusca('')
                definirSelecionada(turma)
              }}>Ver inscritos</button>,
            ] }))} />
        )}</Consulta>
      </>}
    </section>
  )
}
