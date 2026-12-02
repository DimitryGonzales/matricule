package br.edu.matricule.provisionamento;

import java.nio.CharBuffer;
import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import br.edu.matricule.dominio.Perfil;
import br.edu.matricule.dominio.Usuario;
import br.edu.matricule.persistencia.RepositorioUsuarios;
import br.edu.matricule.seguranca.AutenticacaoPorSenha;

@Component
@Profile("provisionamento")
class ProvisionarUsuario implements ApplicationRunner {

    private final RepositorioUsuarios usuarios;
    private final MongoTemplate mongo;
    private final PasswordEncoder senhas;

    ProvisionarUsuario(RepositorioUsuarios usuarios, MongoTemplate mongo, PasswordEncoder senhas) {
        this.usuarios = usuarios;
        this.mongo = mongo;
        this.senhas = senhas;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        var login = AutenticacaoPorSenha.normalizarLogin(opcao(argumentos, "login"));
        var perfil = lerPerfil(opcao(argumentos, "perfil"));
        if (login.isEmpty() || login.length() > 100) {
            throw new IllegalArgumentException("Informe um login com até 100 caracteres.");
        }

        var console = System.console();
        if (console == null) {
            throw new IllegalStateException("Abra um terminal interativo para digitar a senha.");
        }
        var senha = console.readPassword("Senha da nova conta: ");
        if (senha == null) {
            throw new IllegalArgumentException("Informe uma senha.");
        }

        try {
            if (senha.length < 12 || senha.length > 256 || CharBuffer.wrap(senha).chars().allMatch(Character::isWhitespace)) {
                throw new IllegalArgumentException("A senha deve ter entre 12 e 256 caracteres.");
            }
            var hash = senhas.encode(CharBuffer.wrap(senha));
            mongo.indexOps(Usuario.class).createIndex(new Index().on("login", Sort.Direction.ASC).unique());
            try {
                usuarios.insert(new Usuario(UUID.randomUUID().toString(), login, hash, perfil));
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
