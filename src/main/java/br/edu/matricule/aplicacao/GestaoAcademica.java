package br.edu.matricule.aplicacao;

import java.util.List;
import java.util.Optional;

import br.edu.matricule.dominio.Aluno;
import br.edu.matricule.dominio.CurriculoSemestral;
import br.edu.matricule.dominio.Curso;
import br.edu.matricule.dominio.Disciplina;
import br.edu.matricule.dominio.OfertaDisciplina;
import br.edu.matricule.dominio.PeriodoMatricula;
import br.edu.matricule.dominio.Professor;
import br.edu.matricule.dominio.Semestre;

public interface GestaoAcademica {

    List<Curso> listarCursos();

    Curso salvarCurso(Curso curso);

    List<Disciplina> listarDisciplinas();

    Disciplina salvarDisciplina(Disciplina disciplina);

    List<Aluno> listarAlunos();

    Aluno salvarAluno(Aluno aluno);

    List<Professor> listarProfessores();

    Professor salvarProfessor(Professor professor);

    List<Semestre> listarSemestres();

    Semestre salvarSemestre(Semestre semestre);

    Optional<CurriculoSemestral> consultarCurriculo(String cursoId, String semestreId);

    CurriculoSemestral salvarCurriculo(CurriculoSemestral curriculo);

    List<OfertaDisciplina> listarOfertas(String curriculoId);

    OfertaDisciplina salvarOferta(OfertaDisciplina oferta);

    List<OfertaDisciplina> publicarOfertas(String curriculoId);

    Semestre configurarPeriodo(String semestreId, PeriodoMatricula periodo);
}
