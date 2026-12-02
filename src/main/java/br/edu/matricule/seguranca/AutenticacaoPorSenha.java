package br.edu.matricule.seguranca;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import br.edu.matricule.aplicacao.Autenticacao;
import br.edu.matricule.dominio.Usuario;
import br.edu.matricule.persistencia.RepositorioUsuarios;

@Service
public class AutenticacaoPorSenha implements Autenticacao {

    private final RepositorioUsuarios usuarios;
    private final PasswordEncoder senhas;
    private final String hashDeReserva;

    public AutenticacaoPorSenha(RepositorioUsuarios usuarios, PasswordEncoder senhas) {
        this.usuarios = usuarios;
        this.senhas = senhas;
        this.hashDeReserva = senhas.encode(UUID.randomUUID().toString());
    }

    public static String normalizarLogin(String login) {
        return login.strip().toLowerCase(Locale.ROOT);
    }

    @Override
    public Optional<Identidade> autenticar(String login, String senha) {
        var usuario = usuarios.findByLogin(normalizarLogin(login));
        var hash = usuario.map(Usuario::senhaHash).orElse(hashDeReserva);
        if (!senhas.matches(senha, hash)) {
            return Optional.empty();
        }
        return usuario.map(conta -> new Identidade(conta.id(), conta.perfil()));
    }
}
