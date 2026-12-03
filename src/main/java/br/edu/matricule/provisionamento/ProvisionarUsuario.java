package br.edu.matricule.provisionamento;

import java.nio.CharBuffer;
import java.util.Arrays;
import java.util.Locale;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

import br.edu.matricule.dominio.Perfil;

@Component
@Profile("provisionamento")
class ProvisionarUsuario implements ApplicationRunner {

    private final CriacaoContas contas;

    ProvisionarUsuario(CriacaoContas contas) {
        this.contas = contas;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        var login = opcao(argumentos, "login");
        var perfil = lerPerfil(opcao(argumentos, "perfil"));
        var console = System.console();
        if (console == null) {
            throw new IllegalStateException("Abra um terminal interativo para digitar a senha.");
        }
        var senha = console.readPassword("Senha da nova conta: ");
        if (senha == null) {
            throw new IllegalArgumentException("Informe uma senha.");
        }

        try {
            try {
                contas.criar(login, CharBuffer.wrap(senha), perfil);
            } catch (DuplicateKeyException e) {
                throw new IllegalArgumentException("Já existe uma conta com esse login.");
            }
            console.writer().println("Conta criada com sucesso.");
            console.flush();
        } finally {
            Arrays.fill(senha, '\0');
        }
    }

    private String opcao(ApplicationArguments argumentos, String nome) {
        var valores = argumentos.getOptionValues(nome);
        if (valores == null || valores.size() != 1) {
            throw new IllegalArgumentException("Informe --login e --perfil uma vez cada.");
        }
        return valores.getFirst();
    }

    private Perfil lerPerfil(String valor) {
        try {
            return Perfil.valueOf(valor.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Escolha o perfil ALUNO, PROFESSOR ou SECRETARIA.");
        }
    }
}
