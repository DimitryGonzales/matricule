package br.edu.matricule.provisionamento;

import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import br.edu.matricule.dominio.Perfil;
import br.edu.matricule.dominio.Usuario;
import br.edu.matricule.persistencia.RepositorioUsuarios;
import br.edu.matricule.seguranca.AutenticacaoPorSenha;

@Service
public class CriacaoContas {

    private final RepositorioUsuarios usuarios;
    private final MongoTemplate mongo;
    private final PasswordEncoder senhas;
    private boolean indicePronto;

    public CriacaoContas(RepositorioUsuarios usuarios, MongoTemplate mongo, PasswordEncoder senhas) {
        this.usuarios = usuarios;
        this.mongo = mongo;
        this.senhas = senhas;
    }

    public Usuario criar(String login, CharSequence senha, Perfil perfil) {
        var normalizado = login == null ? "" : AutenticacaoPorSenha.normalizarLogin(login);
        if (normalizado.isEmpty() || normalizado.length() > 100 || perfil == null) {
            throw new IllegalArgumentException("Informe um usuário com até 100 caracteres e um perfil válido.");
        }
        if (senha == null || senha.length() < 12 || senha.length() > 256
            || senha.chars().allMatch(Character::isWhitespace)) {
            throw new IllegalArgumentException("A senha deve ter entre 12 e 256 caracteres.");
        }
        prepararIndice();
        return usuarios.insert(new Usuario(UUID.randomUUID().toString(), normalizado, senhas.encode(senha), perfil));
    }

    private synchronized void prepararIndice() {
        if (indicePronto) return;
        mongo.indexOps(Usuario.class).createIndex(new Index().on("login", Sort.Direction.ASC).unique());
        indicePronto = true;
    }
}
