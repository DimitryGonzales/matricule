# Contratos do Matricule

O navegador usa a API HTTP do Matricule. O back-end registra as inscrições e envia a notificação ao sistema de cobranças. Os nomes de operações abaixo correspondem às interfaces em `br.edu.matricule.aplicacao`. As rotas descrevem o contrato de implementação da API.

## Convenções da API

- Prefixo `/api`. Corpos de requisição e resposta em JSON. Identificadores são strings.
- Datas e horários são instantes ISO 8601, como `2027-02-14T21:00:00Z`. O navegador converte para o fuso institucional ao exibir o período.
- O servidor identifica o aluno ou o professor pela sessão. A sessão usa cookie HTTP-only. Requisições que alteram estado seguem a proteção CSRF da sessão. A autorização também verifica o vínculo com o registro.
- `400` indica formato inválido, `401` sessão ausente ou credenciais inválidas, `403` operação vedada ao perfil, `404` recurso inexistente ou fora do escopo e `409` conflito com o estado atual, como período encerrado, matrícula duplicada ou oferta lotada.
- Erros usam `application/problem+json`, com `status`, `title`, `detail` e um `codigo` estável para a interface exibir o estado correspondente.

## Sessão

| Método e rota | Entrada | Resposta |
| --- | --- | --- |
| `GET /api/csrf` | Cookie de sessão, quando presente | `200` com `{ headerName, token }` para as requisições de escrita. A rota aceita visitas anônimas para preparar o login. |
| `POST /api/sessao` | `{ login, senha }` e cabeçalho CSRF | `200` com `{ usuarioId, perfil }` e cookie de sessão. |
| `GET /api/sessao` | Cookie de sessão | `200` com `{ usuarioId, perfil }`. |
| `DELETE /api/sessao` | Cookie e proteção CSRF | `204` após encerrar a sessão. |

Os valores de `perfil` são `ALUNO`, `PROFESSOR` ou `SECRETARIA`. A resposta de sessão expõe apenas a identidade de acesso. O navegador consulta um novo token CSRF após criar ou encerrar a sessão.

Enviar credenciais incompletas retorna `400` com `CREDENCIAIS_INCOMPLETAS`. Usuário desconhecido e senha incorreta retornam `401` com `CREDENCIAIS_INVALIDAS`. A ausência de sessão retorna `SESSAO_NECESSARIA`. Requisições com CSRF ausente ou inválido retornam `403` com `CSRF_INVALIDO`, e a ausência de autorização do perfil retorna `403` com `ACESSO_NEGADO`. Se o banco estiver indisponível durante o login, o servidor retorna `503` com `AUTENTICACAO_INDISPONIVEL`.

## Criação de contas

| Método e rota | Entrada e resposta |
| --- | --- |
| `POST /api/cadastro` | Recebe `{ login, senha, perfil }` e cria uma conta de aluno, professor ou secretaria conforme a seleção. O padrão é `ALUNO` quando o perfil é omitido. |
| `POST /api/secretaria/contas` | Restrita à secretaria. Recebe `{ login, senha, perfil }` e cria uma conta com o perfil selecionado. |

As rotas de escrita exigem CSRF e retornam `201` com `{ id, login, perfil }`. Um usuário já cadastrado retorna `409`.

## Aluno e professor

| Método e rota | Perfil | Entrada e resposta |
| --- | --- | --- |
| `GET /api/semestres` | Todos | `200` com semestres e respectivos períodos, quando configurados. |
| `GET /api/aluno/semestres/{semestreId}/ofertas` | Aluno | `200` com ofertas do curso acessíveis ao aluno. |
| `GET /api/aluno/semestres/{semestreId}/inscricao` | Aluno | `200` com a inscrição própria e a situação de cada matrícula, ou `404` se ainda não existir. |
| `POST /api/aluno/semestres/{semestreId}/inscricao` | Aluno | Listas ordenadas de IDs de ofertas em `primeirasOpcoes` e `alternativas`. Retorna a inscrição atualizada com `201` ao criar ou `200` ao adicionar escolhas à inscrição existente. |
| `DELETE /api/aluno/semestres/{semestreId}/inscricao/matriculas/{matriculaId}` | Aluno | `200` com a inscrição após registrar o cancelamento. |
| `GET /api/professor/semestres/{semestreId}/turmas` | Professor | `200` com as ofertas do semestre atribuídas ao professor. |
| `GET /api/professor/turmas/{ofertaId}/inscritos` | Professor | `200` com `[{ alunoId, nome, registroAcademico }]` para uma oferta atribuída ao professor. |

Uma oferta retorna `{ id, disciplinaId, codigoDisciplina, nomeDisciplina, professorId, professorNome, turma, totalMatriculados, vagasDisponiveis, situacao }`. O catálogo calcula a lotação a partir da capacidade de 60 e da quantidade de matrículas efetivas. O servidor revalida a capacidade ao registrar a matrícula, mesmo quando o catálogo ainda mostra vaga.

A inscrição retorna `{ id, semestreId, matriculas }`. Cada matrícula retorna `{ id, ofertaId, categoria, ordemPreferencia, situacao, nomeDisciplina, turma }`. A categoria indica primeira opção ou alternativa. A situação distingue registros efetivos, alternativas em espera, confirmações, cancelamentos e alternativas não contempladas. O servidor avalia a janela no intervalo `[inicio, fim)`, bloqueia duplicidade de disciplina mesmo em turmas diferentes e verifica os limites sobre as escolhas vigentes do semestre. Uma solicitação que falha nessas validações retorna o erro sem registrar parte do lote.

## Secretaria

| Método e rota | Entrada e resultado |
| --- | --- |
| `GET /api/secretaria/{recurso}` | `200` com a coleção solicitada. |
| `POST /api/secretaria/{recurso}` | Campos do cadastro. Retorna o registro criado com `201`. |
| `PUT /api/secretaria/{recurso}/{id}` | Campos editáveis do cadastro. Retorna o registro atualizado com `200`. |
| `GET /api/secretaria/contas?perfil={perfil}` | `200` com identidades `{ id, login }` de aluno ou professor, para vincular ao cadastro. |
| `PUT /api/secretaria/semestres/{semestreId}/periodo` | `{ inicio, fim }`. Retorna o semestre com o período configurado. |
| `GET /api/secretaria/semestres/{semestreId}/curriculos?cursoId={cursoId}` | `200` com currículo e ofertas do curso no semestre, ou `404` quando o currículo ainda não existe. |
| `PUT /api/secretaria/semestres/{semestreId}/curriculos/{cursoId}` | `{ disciplinaIds }`. Retorna o currículo com `201` ao criar ou `200` ao atualizar. |
| `POST /api/secretaria/curriculos/{curriculoId}/ofertas` | `{ disciplinaId, professorId, turma }`. Retorna a oferta criada com `201`. |
| `PUT /api/secretaria/curriculos/{curriculoId}/ofertas/{ofertaId}` | Campos editáveis da oferta, incluindo o vínculo ao professor. Retorna a oferta com `200`. |
| `POST /api/secretaria/curriculos/{curriculoId}/publicacao` | Publica as ofertas do currículo. Retorna as ofertas com `200`. |
| `GET /api/secretaria/semestres/{semestreId}/resultado` | `200` com o resultado por oferta ou `409` enquanto a consolidação estiver pendente. |
| `POST /api/secretaria/semestres/{semestreId}/fechamento` | `200` com o resultado, inclusive se o semestre já foi consolidado. Retorna `409` se o período de matrícula ainda não terminou. |

Os recursos de cadastro são `cursos` (`nome`, `creditos`, `disciplinaIds`), `disciplinas` (`codigo`, `nome`), `alunos` (`nome`, `registroAcademico`, `cursoId`, `usuarioId`), `professores` (`nome`, `identificador`, `usuarioId`) e `semestres` (`codigo`). O resultado usa o total efetivo para marcar a oferta como ativa ou cancelada. O agendador e a rota manual chamam a mesma consolidação. As ofertas canceladas preservam no resultado a contagem usada na decisão.

## Notificação de cobrança

Com `COBRANCA_URL` configurada, o adaptador `SistemaCobrancas.notificar` faz um `POST` para essa URL com os campos abaixo. Sem URL, o receptor simulado grava a notificação na coleção `cobrancas_recebidas`.

```json
{
  "notificacaoId": "notif-001",
  "inscricaoId": "inscricao-001",
  "alunoId": "aluno-001",
  "semestreId": "2027.1",
  "ofertaIds": ["oferta-bd101"]
}
```

As ofertas representam as matrículas efetivas aplicáveis na inscrição registrada. O registro da inscrição e da notificação pendente compartilha a mesma transação. Um retorno `2xx` confirma o recebimento. O emissor conserva o identificador e o mesmo conteúdo em uma nova tentativa após falha transitória. O receptor usa `notificacaoId` para impedir duplicação. O contrato de ajustes por cancelamento ou mudança no fechamento depende da política de cobrança.
