# Apresentação e aceite do Matricule

A demonstração acompanha um semestre desde a publicação das ofertas até o fechamento. Use contas e registros fictícios em um banco separado da base de uso regular. O [README](../README.md) traz os comandos de execução e o [guia de desenvolvimento](DESENVOLVIMENTO.md#autenticação-e-contas) explica como criar as contas.

## Preparação

1. Inicie a API e a interface. Confirme de antemão a conexão do ambiente da demonstração com o Atlas ou com o replica set local.
2. Provisione uma conta da secretaria, uma de professor e cinco de aluno. Vincule os cinco alunos ao mesmo curso. No currículo, associe duas disciplinas e publique uma turma de cada uma, ambas com o professor cadastrado.
3. Abra uma janela de matrícula. Registre três alunos em **Banco de Dados** e dois em **Projeto Experimental**. Para um dos dois alunos de Projeto Experimental, registre Banco de Dados como alternativa. Deixe esse aluno disponível para a demonstração de cancelamento e reenvio da inscrição.
4. Para visualizar o receptor simulado, deixe `COBRANCA_URL` vazia e abra as coleções `notificacoes_cobranca` e `cobrancas_recebidas` no cliente do MongoDB. Identifique as notificações pelos IDs da inscrição e do semestre, sem exibir a URI de conexão.

## Demonstração

| Tempo | O que mostrar | Resultado esperado |
| --- | --- | --- |
| 1 min | Apresente o problema e os três perfis. Abra o [diagrama de casos de uso](uml/casos-de-uso.svg). | O papel da secretaria, do aluno, do professor e do receptor de cobranças fica ligado aos fluxos da demonstração. |
| 1 min | Entre como secretaria. Abra o currículo do curso e mostre as ofertas, seus professores e o período vigente. | As duas ofertas publicadas pertencem ao mesmo currículo semestral. |
| 2 min | Entre com o aluno que tem uma primeira opção e uma alternativa. Cancele a matrícula de Projeto Experimental e registre-a novamente como primeira opção. | A vaga é liberada e ocupada novamente. Banco de Dados continua em espera para esse aluno. |
| 1 min | Entre como professor e consulte os inscritos em Banco de Dados. | A lista apresenta três inscrições efetivas. A alternativa do quarto aluno ainda não ocupa vaga. |
| 1 min | Como secretaria, ajuste o fim da janela para um instante que já passou e abra o resultado. Acione o fechamento se o agendador ainda não o tiver processado. | Projeto Experimental é cancelada com dois inscritos. Banco de Dados fica ativa e passa de três para quatro após aproveitar a alternativa. |
| 1 min | Volte ao aluno, confira as duas situações e mostre o recebimento de uma notificação de registro no MongoDB. | A primeira opção tem situação de oferta cancelada, a alternativa está confirmada e o recebimento tem o mesmo identificador da notificação. |
| 1 min | Compare os modelos iniciais com o sistema demonstrado e apresente o cenário da última vaga na suíte de aceite. | Um envio ocupa a 60ª vaga, outro é recusado e um lote rejeitado não altera outras vagas. |

O recebimento demonstra a notificação emitida no registro. Um contrato para ajustes financeiros decorrentes de cancelamento ou fechamento fica a cargo da integração de cobranças.

## Comparação com os modelos iniciais

| Modelo | Referência inicial no histórico | O que conferir na apresentação |
| --- | --- | --- |
| Casos de uso | `62995db` | Compare os três perfis e a notificação de cobrança. Mostre o caso de uso da consolidação manual, que reaproveita o processamento agendado. [Modelo atual](uml/casos-de-uso.svg) |
| Classes | `a6eebec` | Relacione semestre, período, currículo e oferta aos cadastros do portal. Mostre como a inscrição agrupa matrículas e como o instante de criação ordena o aproveitamento de alternativas. Relacione a notificação à inscrição e às ofertas efetivas. [Modelo atual](uml/classes.svg) |
| Arquitetura | `a6eebec` | Siga uma requisição do React até o Spring Boot e o MongoDB. Mostre a gravação da notificação junto com a matrícula e a entrega assíncrona, por HTTP ou pelo receptor simulado. [Modelo atual](uml/arquitetura.svg) |

Para comparar os arquivos-fonte dos diagramas com as primeiras versões, use:

```sh
git diff 62995db -- docs/uml/casos-de-uso.dot
git diff a6eebec -- docs/uml/classes.dot docs/uml/arquitetura.dot
```

## Verificação de aceite

Execute a suíte com JDK 25. Com `MATRICULE_TEST_MONGO_URI` definida, os testes usam o replica set indicado, criam um banco de nome aleatório com prefixo `matricule_aceite_` e removem esse banco ao encerrar. Use uma instância de teste que permita criar coleções e índices. A aplicação e a suíte de aceite usam variáveis distintas para a conexão.

```sh
MATRICULE_TEST_MONGO_URI='mongodb://127.0.0.1:27017/?replicaSet=rs0' mvn verify
npm --prefix frontend ci
npm --prefix frontend run build
```

| Requisitos | Evidência na suíte |
| --- | --- |
| RF01 | `SessaoControllerTest` cobre credenciais, renovação de sessão, CSRF, logout e acesso por perfil. |
| RF02, RF03, RF04 e RF12 | `cadastrosPublicacaoEIsolamentoDoSemestre` confere alterações em cadastros, publicação, atribuição de professor e separação das ofertas por semestre. |
| RF05, RF06 e RF07 | `aplicaLimitesDuplicidadeJanelaEPropriedadeDaMatricula` cobre quatro primeiras opções, duas alternativas, duplicidade, janela e cancelamento da própria matrícula. |
| RF08 | `reservaUltimaVagaUmaVezEReverteLoteRecusado` parte de 59 vagas ocupadas, disputa a 60ª vaga e verifica que uma operação recusada não registra inscrição nem notificação. |
| RF09 e RF10 | `fechaComMinimoEPromoveAlternativaUmaVezComAcessoPorVinculo` verifica ofertas com dois e três inscritos, aproveitamento da alternativa, repetição do fechamento e acesso à lista pelo docente vinculado. |
| RF11 | `repeteNotificacaoComMesmoConteudoERecebimentoUnico` simula falha de entrega, verifica a repetição do conteúdo e confirma a deduplicação do recebimento. |

Os arquivos editáveis e os SVGs dos diagramas ficam em [`docs/uml/`](uml/). As versões iniciais podem ser consultadas no histórico do repositório.
