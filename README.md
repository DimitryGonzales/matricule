# Matricule — Sistema de Matrículas

Portal de matrículas universitárias que reúne o planejamento das ofertas, as inscrições dos alunos e a consulta de turmas em uma única aplicação com acesso por perfil.

## Índice

- [Sobre o projeto](#sobre-o-projeto)
- [Funcionalidades principais](#funcionalidades-principais)
- [Tecnologias](#tecnologias)
- [Arquitetura](#arquitetura)
- [Instalação e execução](#instalação-e-execução)
- [Deploy no Render](#deploy-no-render)
- [Estrutura do repositório](#estrutura-do-repositório)
- [Demonstração e testes](#demonstração-e-testes)
- [Documentação](#documentação)
- [Licença](#licença)

## Sobre o projeto

O Matricule organiza o ciclo de matrículas de um semestre, da publicação das ofertas ao fechamento das turmas. A secretaria administra o catálogo e o calendário, os alunos acompanham as próprias inscrições e os professores consultam os inscritos nas turmas atribuídas a eles.

## Funcionalidades principais

| Perfil | Funcionalidades |
| --- | --- |
| Aluno | Consultar as ofertas do próprio curso e a disponibilidade de vagas, registrar primeiras opções e alternativas, cancelar matrículas no prazo e acompanhar o resultado. |
| Professor | Consultar suas turmas por semestre e a lista de alunos matriculados em cada uma. |
| Secretaria | Gerenciar cursos, disciplinas, alunos, professores e semestres, organizar currículos, publicar ofertas, definir a janela de matrícula e acompanhar o fechamento. |

Cada oferta comporta até 60 matrículas e precisa de pelo menos três alunos matriculados no fechamento para ficar ativa. O registro da inscrição semestral enfileira uma notificação para o sistema de cobranças.

## Tecnologias

| Componente | Tecnologia |
| --- | --- |
| Front-end | React e Vite |
| Back-end | Java 25, Spring Boot 4.0.x, Spring Security e Maven |
| Persistência | MongoDB Atlas ou MongoDB local em replica set |
| Testes | JUnit e Spring MockMvc |

## Arquitetura

O navegador consome a API HTTP do Spring Boot. O back-end aplica as permissões por perfil, executa as regras de matrícula e persiste os dados no MongoDB. A inscrição, a ocupação das vagas e a notificação pendente são gravadas na mesma transação. A entrega da notificação ocorre de forma assíncrona.

![Arquitetura entre navegador, back-end, MongoDB e sistema de cobranças](docs/uml/arquitetura.svg)

## Instalação e execução

### Pré-requisitos

- JDK 25 e Maven.
- Node.js 20.19 ou superior na série 20, ou Node.js 22.12 ou superior, com npm.
- Acesso a um cluster MongoDB Atlas ou a um replica set local.

### Variáveis de ambiente

Na raiz do repositório, use o [`.env.example`](.env.example) como referência para criar o arquivo local `.env`. Preencha os valores no formato `CHAVE=valor`, sem aspas.

| Variável | Finalidade |
| --- | --- |
| `MONGODB_URI` | URI de conexão do MongoDB. Para um replica set local, inclua o nome do conjunto na URI. |
| `MONGODB_DATABASE` | Nome do banco de dados. O padrão é `matricule`. |
| `SESSION_COOKIE_SECURE` | Use `true` em HTTPS. O padrão é `false` para execução local por HTTP. |
| `COBRANCA_URL` | URL completa do receptor HTTP. Quando vazia, os recebimentos são registrados no simulador local. |

### Iniciar a aplicação

Na raiz do repositório, execute:

```sh
npm run setup
npm run dev
```

`npm run setup` instala as dependências do front-end e prepara o back-end com Maven. `npm run dev` executa `spring-boot:run` na raiz e inicia o Vite no diretório `frontend`. Se a porta 8080 estiver ocupada, a API usa outra porta local e o Vite encaminha as solicitações para ela. Para escolher uma porta específica, forneça `SERVER_PORT` ao executar `npm run dev`. Encerre os dois serviços com Ctrl+C.

Acesse [o portal local](http://localhost:5173), selecione **Criar uma conta** e escolha **Aluno**, **Professor** ou **Secretaria**. A secretaria também pode criar contas na aba **Contas** e [vinculá-las aos cadastros](docs/DESENVOLVIMENTO.md#autenticação-e-contas).

## Deploy no Render

1. No Render, escolha **New → Blueprint** e selecione o repositório. O [`render.yaml`](render.yaml) cria um serviço web Docker com deploy automático a cada commit enviado à branch vinculada.
2. Informe `MONGODB_URI` no painel do Render. A configuração usa o banco `matricule` por padrão. Se o MongoDB Atlas restringir conexões, autorize os [endereços de saída do serviço](https://render.com/docs/outbound-ip-addresses) na lista de acesso do cluster.
3. Abra a URL HTTPS do serviço. O Spring Boot serve o portal e a API no mesmo domínio. O Render verifica o serviço por `/health`.

A imagem habilita o cookie de sessão seguro por padrão. `COBRANCA_URL` é opcional e pode ser configurada no ambiente do serviço. O cadastro público continua permitindo escolher qualquer perfil, inclusive Secretaria. No plano gratuito, as tarefas agendadas ficam suspensas enquanto o serviço estiver inativo.

## Estrutura do repositório

| Caminho | Conteúdo |
| --- | --- |
| [`frontend/`](frontend/) | Interface e configuração do Vite. |
| [`src/main/`](src/main/) | Aplicação Spring Boot, domínio, persistência e integração. |
| [`src/test/`](src/test/) | Testes da API e dos fluxos de matrícula. |
| [`docs/`](docs/) | Requisitos, contratos, diagramas e roteiro de demonstração. |

## Demonstração e testes

O [roteiro de demonstração](docs/APRESENTACAO.md) descreve a preparação dos dados fictícios, a passagem pelos três perfis e os resultados esperados.

```sh
mvn test
npm run build
```

A [suíte de aceite](docs/APRESENTACAO.md#verificação-de-aceite) usa um replica set separado e roda quando a variável `MATRICULE_TEST_MONGO_URI` está definida.

## Documentação

- [Casos de uso](docs/DESENVOLVIMENTO.md#modelo-de-análise)
- [Histórias de usuário e critérios de aceite](docs/DESENVOLVIMENTO.md#requisitos-e-histórias-de-usuário)
- [Modelo de classes](docs/DESENVOLVIMENTO.md#modelo-de-classes)
- [Contratos da API e de cobrança](docs/CONTRATOS.md)

## Licença

Distribuído sob a [GNU General Public License, versão 3](LICENSE).
