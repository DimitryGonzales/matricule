package br.edu.matricule.persistencia;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import com.mongodb.MongoException;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import br.edu.matricule.aplicacao.ErroAcademico;
import br.edu.matricule.dominio.Aluno;
import br.edu.matricule.dominio.CurriculoSemestral;
import br.edu.matricule.dominio.Disciplina;
import br.edu.matricule.dominio.InscricaoSemestral;
import br.edu.matricule.dominio.NotificacaoCobranca;
import br.edu.matricule.dominio.OfertaDisciplina;
import br.edu.matricule.dominio.Professor;
import br.edu.matricule.dominio.Semestre;

@Component
public class DadosAcademicos {

    private final MongoTemplate mongo;
    private final TransactionTemplate transacoes;
    private boolean indicesProntos;

    public DadosAcademicos(MongoTemplate mongo, MongoTransactionManager transacoes) {
        this.mongo = mongo;
        this.transacoes = new TransactionTemplate(transacoes);
    }

    public MongoTemplate mongo() {
        return mongo;
    }

    public static String novoId() {
        return UUID.randomUUID().toString();
    }

    public static Query por(String campo, Object valor) {
        return Query.query(Criteria.where(campo).is(valor));
    }

    public <T> T exigir(String id, Class<T> tipo) {
        if (id == null || id.isBlank()) throw ErroAcademico.invalido("Informe o identificador do registro.");
        var registro = mongo.findById(id, tipo);
        if (registro == null) throw ErroAcademico.ausente("Registro não encontrado.");
        return registro;
    }

    public <T> List<T> listar(Class<T> tipo, String ordem) {
        return mongo.find(new Query().with(Sort.by(ordem)), tipo);
    }

    public Semestre bloquearSemestre(String id) {
        var semestre = mongo.findAndModify(por("_id", id), new Update().inc("versaoOperacao", 1),
            FindAndModifyOptions.options().returnNew(true), Semestre.class);
        if (semestre == null) throw ErroAcademico.ausente("Semestre não encontrado.");
        return semestre;
    }

    public <T> T transacao(Supplier<T> operacao) {
        prepararIndices();
        for (int tentativa = 0; ; tentativa++) {
            try {
                return transacoes.execute(status -> operacao.get());
            } catch (RuntimeException erro) {
                if (!podeRepetir(erro)) throw erro;
                if (tentativa == 9) {
                    throw ErroAcademico.conflito("OPERACAO_CONCORRENTE", "A solicitação concorreu com outra operação. Tente novamente.");
                }
                try {
                    Thread.sleep(10L * (tentativa + 1));
                } catch (InterruptedException interrupcao) {
                    Thread.currentThread().interrupt();
                    throw erro;
                }
            }
        }
    }

    private boolean podeRepetir(Throwable erro) {
        for (var causa = erro; causa != null; causa = causa.getCause()) {
            if (causa instanceof MongoException mongoErro) {
                return mongoErro.hasErrorLabel("TransientTransactionError")
                    && !mongoErro.hasErrorLabel("UnknownTransactionCommitResult");
            }
        }
        return false;
    }

    public synchronized void prepararIndices() {
        if (indicesProntos) return;
        unico(Disciplina.class, "codigo");
        unico(Semestre.class, "codigo");
        unico(Aluno.class, "usuarioId");
        unico(Aluno.class, "registroAcademico");
        unico(Professor.class, "usuarioId");
        unico(Professor.class, "identificador");
        unico(CurriculoSemestral.class, "cursoId", "semestreId");
        unico(OfertaDisciplina.class, "curriculoId", "disciplinaId", "turma");
        unico(InscricaoSemestral.class, "alunoId", "semestreId");
        mongo.indexOps(InscricaoSemestral.class).createIndex(new Index().on("semestreId", Sort.Direction.ASC));
        mongo.indexOps(NotificacaoCobranca.class).createIndex(new Index()
            .on("enviadaEm", Sort.Direction.ASC).on("proximaTentativaEm", Sort.Direction.ASC));
        indicesProntos = true;
    }

    private void unico(Class<?> tipo, String... campos) {
        var indice = new Index().unique();
        for (var campo : campos) indice.on(campo, Sort.Direction.ASC);
        mongo.indexOps(tipo).createIndex(indice);
    }

    @Configuration(proxyBeanMethods = false)
    static class Configuracao {

        @Bean
        MongoTransactionManager gerenciadorMongo(MongoDatabaseFactory fabrica) {
            return new MongoTransactionManager(fabrica);
        }

        @Bean
        Clock relogioMatricule() {
            return Clock.systemUTC();
        }
    }
}
