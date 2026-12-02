import { useEffect, useState } from 'react'
import AlunoPortal from './AlunoPortal.jsx'
import ProfessorPortal from './ProfessorPortal.jsx'
import SecretariaPortal from './SecretariaPortal.jsx'
import { Consulta, Seletor, useConsulta } from './uiAcademica.jsx'
import './academico.css'

export default function PortalAcademico({ perfil }) {
  const semestres = useConsulta('/api/semestres', false, true)
  const [semestreId, definirSemestre] = useState('')
  const [agora, definirAgora] = useState(Date.now)

  useEffect(() => {
    const timer = window.setInterval(() => definirAgora(Date.now()), 15_000)
    return () => window.clearInterval(timer)
  }, [])

  return (
    <Consulta consulta={semestres}>
      {lista => {
        const semestre = lista.find(item => item.id === semestreId) ?? lista.at(-1)
        return (
          <div className="area-academica">
            {lista.length > 0 && <div className="seletor-semestre">
              <Seletor rotulo="Semestre" valor={semestre.id} alterar={definirSemestre}
                opcoes={lista.map(item => ({ id: item.id, texto: item.codigo }))} />
              <button className="botao-secundario" disabled={semestres.carregando} onClick={semestres.atualizar}>Atualizar</button>
            </div>}
            {perfil === 'SECRETARIA'
              ? <SecretariaPortal semestre={semestre} agora={agora} semestres={lista} atualizarSemestres={semestres.atualizar} />
              : !semestre ? <p className="vazio-academico">Nenhum semestre disponível.</p>
                : perfil === 'ALUNO' ? <AlunoPortal key={semestre.id} semestre={semestre} agora={agora} />
                  : <ProfessorPortal key={semestre.id} semestre={semestre} agora={agora} />}
          </div>
        )
      }}
    </Consulta>
  )
}
