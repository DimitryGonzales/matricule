package br.edu.matricule.aplicacao;

import java.util.List;
import java.util.Optional;

import br.edu.matricule.dominio.InscricaoSemestral;
import br.edu.matricule.dominio.OfertaDisciplina;

public interface Inscricoes {

    List<OfertaDisciplina> listarOfertas(String alunoId, String semestreId);

    Optional<InscricaoSemestral> consultarInscricao(String alunoId, String semestreId);

    Registro registrar(
        String alunoId,
        String semestreId,
        List<String> primeirasOpcoes,
        List<String> alternativas
    );

    InscricaoSemestral cancelarMatricula(String alunoId, String semestreId, String matriculaId);

    record Registro(InscricaoSemestral inscricao, boolean criada) {
    }
}
