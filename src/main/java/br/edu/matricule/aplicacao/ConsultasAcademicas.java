package br.edu.matricule.aplicacao;

import java.util.List;

import br.edu.matricule.dominio.Aluno;
import br.edu.matricule.dominio.OfertaDisciplina;

public interface ConsultasAcademicas {

    List<OfertaDisciplina> listarTurmas(String professorId, String semestreId);

    List<Aluno> consultarInscritos(String professorId, String ofertaId);

    List<OfertaDisciplina> consultarFechamento(String semestreId);
}
