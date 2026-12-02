# Desenvolvimento do Matricule

Interface, requisitos, modelagem e testes do Sistema de Matrículas. A visão geral do produto está no [README principal](../README.md).

- [Interface e mapa de telas](#interface)
- [Modelo de análise e casos de uso](#modelo-de-análise)
- [Requisitos e histórias de usuário](#requisitos-e-histórias-de-usuário)
- [Premissas de negócio e integração](#premissas-de-negócio-e-integração)
- [Arquitetura](#arquitetura)
- [Autenticação e contas](#autenticação-e-contas)
- [Contratos da API e de cobrança](CONTRATOS.md)
- [Etapas de desenvolvimento](#etapas-de-desenvolvimento)
- [Cenários de teste](#cenários-de-teste)

## Interface

O arquivo de Figma Design reúne o mapa de navegação, wireframes de referência, componentes editáveis e o protótipo clicável dos três perfis. O guia reúne atalhos para os percursos principais e para os cenários de exceção. No login do protótipo, selecione uma conta de demonstração para simular o acesso ao perfil.

- [Arquivo de design e guia de navegação](https://www.figma.com/design/fiv3p14hCfyRB13BB6GaRl/Untitled?node-id=63-4557)
- [Protótipo desktop](https://www.figma.com/proto/fiv3p14hCfyRB13BB6GaRl/Untitled?node-id=61-2&starting-point-node-id=61-2)
- [Protótipo móvel](https://www.figma.com/proto/fiv3p14hCfyRB13BB6GaRl/Untitled?node-id=63-3966&starting-point-node-id=63-3966)

O protótipo usa dados fictícios, textos em português e telas desktop, com versões móveis dos fluxos centrais. Tabelas e formulários devem se adaptar a telas estreitas. As cores de estado devem vir acompanhadas de texto. Os campos devem ter rótulos, mensagens de validação associadas e indicadores de foco para navegação por teclado.

### Mapa de telas

| Perfil | Tela ou superfície | Conteúdo e ações | Estados da interface |
| --- | --- | --- | --- |
| Todos | Login | Usuário e senha, exibição opcional da senha e entrada. O perfil da conta direciona ao painel correspondente. | Inicial, preenchimento obrigatório, autenticação em andamento, credenciais inválidas e falha de conexão. |
| Todos | Sessão e acesso | Sair, retornar ao login quando a sessão expirar, voltar à área autorizada em caso de acesso indevido. | Sessão expirada e acesso negado. |
| Aluno | Semestre e catálogo | Semestre, janela de matrícula, busca de ofertas, identificação da disciplina, professor quando atribuído, disponibilidade e acesso à seleção. | Período futuro, aberto e encerrado, oferta lotada, catálogo vazio e busca sem resultado. |
| Aluno | Minhas escolhas | Grupos de primeira opção e alternativas, contadores separados, inclusão e remoção das escolhas antes da confirmação. | Seleção vazia, parcial, limite atingido e disciplina já escolhida. |
| Aluno | Revisão e envio | Resumo por grupo, prazo da ação, envio e confirmação do registro. | Enviando, registro realizado, vaga ocupada durante o envio, período encerrado e falha de registro com opção de tentar novamente. |
| Aluno | Minhas matrículas | Disciplinas do semestre, tipo da escolha, situação de cada item, resultado após o fechamento e ação de cancelar dentro da janela. | Sem matrículas, registrada, alternativa em espera ou aproveitada conforme decisão de negócio, cancelada pelo aluno e oferta cancelada. |
| Aluno | Cancelamento | Diálogo que identifica a disciplina e permite confirmar ou voltar. | Cancelamento realizado, período encerrado e falha na operação. |
| Professor | Minhas turmas | Ofertas atribuídas ao professor por semestre, estado e quantidade de inscritos. | Turmas disponíveis, nenhuma turma e oferta cancelada. |
| Professor | Alunos da turma | Cabeçalho com semestre e disciplina, lista com nome e identificador acadêmico. | Lista preenchida, vazia e acesso sem permissão. |
| Secretaria | Painel de semestres | Semestres e estado dos respectivos períodos, com atalhos para currículo, ofertas e cadastros. | Semestre em preparação, inscrição aberta, janela encerrada e resultado consolidado. |
| Secretaria | Cursos | Lista e formulário com nome, créditos e associação de disciplinas ao curso. | Lista vazia, criação, edição e validação dos campos. |
| Secretaria | Disciplinas | Lista e formulário com identificação e nome da disciplina. | Lista vazia, criação, edição e validação dos campos. |
| Secretaria | Professores | Lista e formulário para identificação do professor e associação à conta de acesso. | Lista vazia, criação, edição e dados duplicados. |
| Secretaria | Alunos | Lista e formulário para identificação do aluno, vínculo ao curso no modelo proposto e associação à conta de acesso. | Lista vazia, criação, edição e dados duplicados. |
| Secretaria | Currículo e ofertas do semestre | Seleção de curso e semestre, composição do currículo, oferta das disciplinas, atribuição de professor e disponibilização para matrícula. | Currículo em edição, ofertas sem professor, ofertas publicadas e conflito de cadastro. |
| Secretaria | Período de matrícula | Configuração de data e horário de início e fim, visualização da situação e acesso ao resultado. | Datas inválidas, período agendado, aberto e encerrado. |
| Secretaria | Resultado do fechamento | Total por oferta, situação ativa ou cancelada, detalhes do resultado e acompanhamento da consolidação. | Aguardando consolidação, processamento concluído e falha recuperável. |

Listagens e formulários incluem carregamento, sucesso, erro e retorno à tela de origem conforme a ação. O registro de entrega permite acompanhar a notificação ao sistema de cobranças.

### Percursos do protótipo

1. **Secretaria** entra, cadastra ou seleciona os dados acadêmicos, monta a oferta semestral, atribui professores, agenda o período e consulta o resultado do fechamento.
2. **Aluno** entra, consulta o catálogo, preenche as duas categorias de escolha, revisa, registra, cancela uma matrícula no prazo e consulta o resultado após o fechamento.
3. **Professor** entra, escolhe o semestre, abre uma turma atribuída a ele e consulta os inscritos.
4. **Exceções** cobrem credenciais inválidas, sessão expirada, limite de escolhas, oferta lotada durante o envio, período encerrado e oferta com inscritos insuficientes.

Cada ação principal deve abrir a tela correspondente ou exibir o resultado da operação.

## Modelo de análise

![Diagrama UML com os casos de uso de aluno, professor, secretaria e sistema de cobranças](uml/casos-de-uso.svg)

O retângulo delimita o sistema Matricule. As associações indicam os casos de uso de cada ator. A relação «include» indica que o registro da inscrição semestral aciona a notificação ao sistema de cobranças. A autenticação é precondição das operações dos perfis internos.

O fechamento considera as matrículas efetivas no fim da janela. Alunos consultam o resultado das próprias inscrições. A secretaria consulta o resultado consolidado por oferta. O enunciado exige a consolidação no fim do período, e o mecanismo que a dispara segue como decisão de projeto.

| Caso de uso | Ator | Requisitos |
| --- | --- | --- |
| UC01 · Autenticar usuário | Aluno, professor e secretaria | RF01 |
| UC02 · Manter cursos e disciplinas | Secretaria | RF02 |
| UC03 · Manter alunos e professores | Secretaria | RF03 |
| UC04 · Gerar currículo e publicar ofertas | Secretaria | RF04 |
| UC05 · Configurar período de matrícula | Secretaria | RF05 |
| UC06 · Registrar inscrição semestral | Aluno | RF05, RF06, RF08 e RF11 |
| UC07 · Cancelar matrícula própria | Aluno | RF05 e RF07 |
| UC08 · Consultar resultado do fechamento | Aluno e secretaria | RF09 |
| UC09 · Consultar inscritos da própria turma | Professor | RF10 |
| UC10 · Notificar o sistema de cobranças | Sistema de cobranças, como receptor | RF11 |
| UC11 · Consultar ofertas do semestre | Aluno | RF12 |

O [fonte do diagrama](uml/casos-de-uso.dot) é versionável. Para atualizar a imagem, execute `dot -Tsvg docs/uml/casos-de-uso.dot -o docs/uml/casos-de-uso.svg` com Graphviz.

## Requisitos e histórias de usuário

| ID | História | Critério de aceite |
| --- | --- | --- |
| RF01 | Como aluno, professor ou membro da secretaria, quero entrar com usuário e senha para acessar minha área. | O sistema autentica credenciais válidas, rejeita credenciais inválidas e aplica as permissões do perfil em cada operação. |
| RF02 | Como secretaria, quero manter cursos e disciplinas para organizar o catálogo acadêmico. | Cada curso tem nome, número de créditos e disciplinas associadas. As informações podem ser consultadas e atualizadas. |
| RF03 | Como secretaria, quero manter os dados de alunos e professores para utilizá-los nos processos acadêmicos. | A secretaria pode consultar e atualizar registros de alunos e professores. As contas associadas permitem autenticação conforme o perfil. |
| RF04 | Como secretaria, quero gerar o currículo de cada semestre para oferecer as disciplinas previstas. | É possível definir as disciplinas oferecidas e identificar o professor responsável pelas turmas que ele poderá consultar. O mesmo cadastro de disciplina pode compor ofertas de semestres distintos. |
| RF05 | Como secretaria, quero definir o período de matrícula para controlar quando os alunos podem alterar suas inscrições. | A janela tem início e fim válidos. A API autoriza matrícula e cancelamento apenas durante o período aplicável. |
| RF06 | Como aluno, quero registrar disciplinas de primeira opção e alternativas para expressar minhas preferências. | O sistema distingue as categorias, impede uma quinta primeira opção e uma terceira alternativa e informa o resultado de cada tentativa. O mínimo para envio e o aproveitamento de alternativas seguem as [premissas de negócio](#premissas-de-negócio-e-integração). |
| RF07 | Como aluno, quero cancelar uma matrícula durante o período para alterar minhas escolhas. | O aluno só pode cancelar inscrições próprias dentro da janela. O cancelamento atualiza a situação da inscrição e a disponibilidade conforme a política da oferta. |
| RF08 | Como secretaria, quero limitar cada oferta a 60 inscritos para respeitar sua capacidade. | O 60º inscrito pode ocupar a última vaga e a inscrição seguinte é recusada. Envios simultâneos também respeitam o limite. |
| RF09 | Como membro da secretaria, quero consultar o resultado do fechamento para saber quais ofertas ocorrerão. Como aluno, quero saber a situação final das minhas inscrições. | Ao fim da janela, ofertas com pelo menos três matriculados ficam ativas. Abaixo desse total, a oferta é cancelada. A secretaria vê o resultado por oferta, e o aluno vê a situação das próprias inscrições. |
| RF10 | Como professor, quero consultar os matriculados das minhas turmas para conhecer os alunos que vou atender. | O professor autenticado consulta as inscrições das ofertas atribuídas a ele. A API bloqueia o acesso às listas das demais ofertas. |
| RF11 | Como sistema de cobranças, quero receber a notificação do registro da inscrição semestral para cobrar as disciplinas daquele semestre. | O registro dispara uma notificação com referência ao aluno, ao semestre e às disciplinas aplicáveis. A demonstração comprova o recebimento. |
| RF12 | Como aluno, quero consultar as ofertas do semestre para escolher em quais disciplinas me inscrever. | O catálogo identifica as disciplinas oferecidas, o professor quando atribuído e a disponibilidade. Com a janela fechada ou a oferta lotada, a consulta continua disponível e novas inscrições ficam bloqueadas. |

### Requisitos técnicos e de qualidade

- Usar Java com JDK 25 e Spring Boot 4.0.x no back-end, Apache Maven para build e dependências, React com Vite no front-end e MongoDB Atlas para persistência.
- Validar senhas por hash e manter credenciais do banco e da integração em configuração de ambiente. Aplicar autorização no servidor por perfil e por vínculo com o registro, como aluno dono da matrícula ou professor da turma.
- Validar prazos, limites, duplicidade e capacidade no servidor. Usar o relógio do servidor e adotar o fuso institucional na exibição das janelas.
- Preservar a consistência das vagas e matrículas em solicitações simultâneas, cancelamentos e novas tentativas. Registrar a entrega de notificações para permitir reenvio sem duplicar o efeito de cobrança.
- Versionar os modelos UML junto com o código no GitHub.

## Premissas de negócio e integração

As premissas descrevem as regras consideradas na modelagem e as questões de negócio que o enunciado deixa abertas.

| Questão | Premissa |
| --- | --- |
| As quatro primeiras opções são um teto ou uma quantidade obrigatória para enviar? | Prototipar como teto de quatro, com até duas alternativas opcionais. Confirmar a condição mínima de envio. |
| O que acontece com as alternativas? | Apresentá-las como escolhas ordenadas em espera. Confirmar quando podem virar matrícula, qual a ordem de prioridade entre alunos e se substituem primeiras opções recusadas ou canceladas. Contar para o mínimo e o máximo apenas quando efetivadas. A ordem desse processamento precisa ser definida antes de implementar o fechamento. |
| Qual é a unidade de contagem? | Aplicar o mínimo de três e o máximo de 60 por oferta da disciplina no semestre. Confirmar se uma disciplina pode ter múltiplas turmas no mesmo semestre e como elas se relacionam ao currículo. |
| Uma vaga liberada por cancelamento reabre a oferta? | Reabrir a oferta enquanto a janela estiver vigente e houver capacidade. Fechar novas inscrições a partir do horário de término. |
| O aluno pode enviar a mesma disciplina nas duas categorias? | Bloquear duplicidades no mesmo semestre. Confirmar se pré-requisitos, choques de horário ou escolha de disciplinas de outros cursos entram no escopo. |
| Como o semestre é consolidado? | Consolidar ao fim da janela, com execução repetível sem duplicar efeitos. Confirmar se a secretaria também precisa iniciar ou repetir a operação pela interface. |
| Como serão provisionadas as contas? | Usar contas de demonstração para os três perfis e planejar o vínculo de alunos e professores aos respectivos usuários. Validar quem cria a senha inicial e se haverá troca de senha pela interface. |
| Como integrar com cobranças e ajustar alterações? | Notificar após o registro da inscrição, como pede o enunciado. Confirmar o contrato, quais inscrições geram cobrança e como comunicar cancelamentos e o resultado do fechamento. Usar um receptor simulado para a demonstração se nenhum serviço for fornecido. |

### Regras do protótipo funcional

- Uma inscrição exige pelo menos uma primeira opção vigente. O aluno pode ter até quatro primeiras opções e duas alternativas. As alternativas ficam em espera durante o período de matrícula e não ocupam vagas.
- No fechamento, o sistema primeiro identifica as ofertas com pelo menos três matrículas efetivas. Depois, por ordem de criação da inscrição e de preferência das alternativas, pode substituir uma primeira opção cancelada por uma alternativa que já atingiu o mínimo e ainda tem vaga.
- Cada turma tem capacidade própria de 60 matrículas. O aluno pode escolher apenas uma turma de cada disciplina e apenas entre as ofertas do currículo do seu curso.
- A consolidação automática consulta períodos encerrados. A secretaria pode executá-la pela interface depois do término. Repetir a consolidação devolve o mesmo resultado.
- A notificação de cobrança registra as ofertas efetivas da inscrição no momento do envio da solicitação. O receptor simulado grava um recebimento por identificador. O contrato de ajustes por cancelamento e por promoção no fechamento depende da política do sistema de cobranças.

### Configuração local do MongoDB Atlas

Use o [`.env.example`](../.env.example) como referência para criar o arquivo local `.env`. Defina `MONGODB_URI` com a URI de conexão do Atlas e `MONGODB_DATABASE` com o nome do banco, por padrão `matricule`. A URI contém as credenciais e deve ficar no arquivo local ignorado pelo Git ou nas variáveis do ambiente em que o back-end roda.

O Spring Boot carrega o `.env` da raiz do projeto no formato `CHAVE=valor`, sem aspas. As variáveis do ambiente têm precedência. A partir da raiz, execute `mvn package` com JDK 25 para gerar o JAR. Execute `mvn spring-boot:run` para iniciar o back-end com a configuração local.

As operações de matrícula, fechamento e publicação usam transações. Em ambiente local, conecte o back-end a um MongoDB configurado como replica set, com o nome do replica set na URI. O Atlas oferece essa topologia para as conexões usuais do cluster.

Para usar um receptor HTTP de cobrança, defina `COBRANCA_URL` com a URL completa do endpoint. O agendador reenvia notificações pendentes com o mesmo identificador e conteúdo. Sem a variável, o MongoDB registra os recebimentos do simulador.

## Autenticação e contas

As contas ficam na coleção `usuarios` do MongoDB. O login é armazenado em minúsculas e indexado como único. A senha é armazenada como hash PBKDF2 com salt. O perfil da conta determina quais rotas da API o servidor autoriza.

Para criar uma conta, execute o JAR a partir da raiz do repositório em um terminal interativo.

```sh
mvn package
java -jar target/matricule-0.1.0-SNAPSHOT.jar --spring.profiles.active=provisionamento --login=marina.alves --perfil=ALUNO
```

Use `ALUNO`, `PROFESSOR` ou `SECRETARIA` em `--perfil`. O programa pede uma senha de 12 a 256 caracteres sem exibi-la. O provisionamento utiliza o banco indicado pelo `.env` ou pelo ambiente e recusa um login já existente.

O identificador da sessão é renovado após autenticar, e a sessão expira após 30 minutos de inatividade. O cookie é tem o atributo `HttpOnly` e usa `SameSite=Lax`. Configure `SESSION_COOKIE_SECURE=true` em HTTPS. A interface acessa `/api` no mesmo domínio. Em desenvolvimento o proxy do Vite encaminha essas chamadas ao back-end em `http://127.0.0.1:8080`. Em uma publicação, o servidor web deve encaminhar `/api` ao Spring Boot e servir o front-end nas outras rotas.

`mvn test` executa os testes de sessão, senha, CSRF e autorização com um repositório simulado. No diretório `frontend`, `npm run build` gera os arquivos estáticos em `dist/`.

## Arquitetura

O front-end React consome uma API do Spring Boot. O back-end concentra autenticação, cadastros, currículo e ofertas, matrículas, fechamento e integração de cobrança. O MongoDB Atlas guarda o estado acadêmico e os registros de integração. A fronteira com o sistema de cobranças fica em um adaptador, permitindo demonstrar a entrega com um receptor simulado.

![Arquitetura entre navegador, back-end, Atlas e sistema de cobranças](uml/arquitetura.svg)

A API HTTP traduz requisições em chamadas às interfaces de aplicação e expõe DTOs. O [contrato da API e de cobrança](CONTRATOS.md) define as rotas, os dados trocados e os retornos esperados.

### Modelo de classes

![Diagrama de classes do domínio de matrículas](uml/classes.svg)

| Conceito | Responsabilidade |
| --- | --- |
| Usuário | Identidade de acesso, hash da senha e perfil de aluno, professor ou secretaria. |
| Aluno e Professor | Identificação acadêmica, vínculo com usuário e relação com curso ou ofertas conforme o papel. |
| Curso e Disciplina | Catálogo acadêmico. Um curso reúne disciplinas e tem total de créditos. |
| Semestre, Período de Matrícula e Currículo Semestral | Identificação do ciclo letivo, janela de ações e composição das disciplinas previstas por curso no semestre. |
| Oferta de Disciplina | Instância semestral de uma disciplina, professor responsável, ocupação e situação após o fechamento. |
| Inscrição Semestral e Matrícula | Agrupamento das escolhas do aluno, categoria de cada escolha e situação de cada inscrição em uma oferta. |
| Notificação de Cobrança | Referência ao registro que originou a notificação, estado da entrega e controle de reenvio. |

O período fica no documento do semestre e as matrículas ficam no documento da inscrição semestral. Os demais vínculos usam identificadores. Um professor pode ficar em aberto no rascunho de uma oferta. A lotação é derivada do total de matrículas efetivas, e a situação da oferta representa publicação e fechamento.

O desenho de persistência usa unicidade por login, por curso e semestre no currículo, por disciplina e turma no currículo e por aluno e semestre na inscrição. Ao registrar ou cancelar uma matrícula, a inscrição e a ocupação da oferta devem mudar na mesma transação. A reserva de vaga condiciona o incremento ao total abaixo de 60. Um novo registro também grava a notificação pendente na mesma transação. O envio ocorre depois da confirmação da transação com um identificador estável para reenvios. O semestre guarda o instante da consolidação para permitir a consulta do resultado e a repetição segura da operação.

Para atualizar os diagramas, execute `dot -Tsvg docs/uml/classes.dot -o docs/uml/classes.svg` e `dot -Tsvg docs/uml/arquitetura.dot -o docs/uml/arquitetura.svg` a partir da raiz do repositório.

## Etapas de desenvolvimento

A tabela descreve a sequência e as entregas do projeto.

| Etapa | Entrega e condição de conclusão |
| --- | --- |
| **1. Formulação da interface** | Mapa de navegação, wireframes, componentes e protótipo clicável no Figma para os três perfis. Revisar os fluxos com o grupo e registrar o link neste guia. |
| **2. Modelo de análise** | Elaborar o diagrama de casos de uso com aluno, professor, secretaria e sistema de cobranças. Consolidar as histórias e os critérios de aceite neste guia. A equipe envia a URL do repositório pelo Canvas. |
| **3. Projeto estrutural** | Elaborar os diagramas de classes e de arquitetura, definir contratos entre front-end, back-end e cobrança, e criar o projeto Maven com Spring Boot, classes, atributos e stubs dos métodos modelados. |
| **4. Autenticação** | Implementar login e saída, validação de senha, sessão e autorização dos três perfis. Verificar navegação por perfil e bloqueio de acesso indevido pela API. |
| **5. Protótipo funcional** | Implementar React + Vite e persistência no Atlas. Entregar em sequência os cadastros e a oferta semestral, o fluxo de matrícula e cancelamento, a consulta do professor, o fechamento e a notificação de cobrança. Cada incremento deve funcionar pela interface e pela API. |
| **6. Revisão e entrega** | Incorporar o retorno da aula aos diagramas, executar os cenários de aceite, atualizar o README e o GitHub e preparar a apresentação com a comparação entre modelos iniciais, alterações e software final. |

## Cenários de teste

- **Autenticação e acesso:** contas válidas dos três perfis, senha incorreta, sessão expirada, aluno tentando acessar inscrições de outro aluno e professor tentando consultar uma turma de outro professor.
- **Cadastro e oferta:** curso com disciplinas associadas, cadastro e atualização de aluno e professor, geração do currículo de um semestre, atribuição de professor e separação das ofertas por semestre.
- **Matrícula e cancelamento:** quarta e quinta primeiras opções, segunda e terceira alternativas, duplicidade, envio e cancelamento dentro e fora da janela, tentativa de cancelar inscrição de outro aluno e comportamento de alternativas conforme a política aprovada.
- **Capacidade e fechamento:** testar 59, 60 e 61 tentativas de ocupação, duas solicitações pela última vaga, cancelamento com vaga liberada e ofertas com dois e três inscritos ao fim da janela. Reexecutar a consolidação e verificar que os efeitos não se repetem.
- **Cobrança:** comprovar o recebimento após a inscrição, simular indisponibilidade temporária do receptor, verificar reenvio sem duplicação e demonstrar os ajustes previstos no contrato.

## Referências

- Laboratório 03 de DIAW — Sistema de Matrículas, enunciado fornecido pelo professor João Paulo Carneiro Aramuni.
- [Template de README da disciplina](https://github.com/joaopauloaramuni/desenvolvimento-e-integracao-de-aplicacoes-web/blob/main/TEMPLATES/template_README.md).
