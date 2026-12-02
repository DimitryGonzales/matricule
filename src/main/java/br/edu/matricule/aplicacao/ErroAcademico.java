package br.edu.matricule.aplicacao;

public class ErroAcademico extends RuntimeException {

    private final int status;
    private final String codigo;

    public ErroAcademico(int status, String codigo, String mensagem) {
        super(mensagem);
        this.status = status;
        this.codigo = codigo;
    }

    public int status() {
        return status;
    }

    public String codigo() {
        return codigo;
    }

    public static ErroAcademico invalido(String mensagem) {
        return new ErroAcademico(400, "DADOS_INVALIDOS", mensagem);
    }

    public static ErroAcademico ausente(String mensagem) {
        return new ErroAcademico(404, "RECURSO_INDISPONIVEL", mensagem);
    }

    public static ErroAcademico conflito(String codigo, String mensagem) {
        return new ErroAcademico(409, codigo, mensagem);
    }
}
