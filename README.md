# Matricule — Sistema de Matrículas

O Matricule é um sistema de matrículas universitárias desenvolvido no Laboratório 03 de Desenvolvimento e Integração de Aplicações Web (DIAW). Ele reúne a oferta de disciplinas, as inscrições dos alunos e a consulta de turmas em um portal com acesso por perfil.

## Funcionalidades

| Perfil | O que pode fazer |
| --- | --- |
| Aluno | Consultar disciplinas ofertadas e vagas, registrar primeiras opções e alternativas, cancelar matrículas dentro do prazo e acompanhar o resultado do semestre. |
| Professor | Consultar suas turmas e a lista de alunos matriculados em cada uma. |
| Secretaria | Gerenciar cursos, disciplinas, alunos e professores, organizar o currículo semestral, definir o período de matrícula e consultar o fechamento das ofertas. |

Cada oferta comporta até 60 matrículas e precisa de pelo menos três alunos matriculados no fechamento para ficar ativa. O registro da inscrição semestral aciona a notificação ao sistema de cobranças.

## Tecnologias

- **Back-end:** Java 25, Spring Boot 4.0.x e Maven.
- **Front-end:** React e Vite.
- **Banco de dados:** MongoDB Atlas.

## Executar localmente

Use JDK 25, Maven e Node.js 22.12 ou superior. Crie um arquivo `.env` na raiz com base no [exemplo](.env.example) e configure a URI do MongoDB Atlas. Com uma [conta provisionada](docs/DESENVOLVIMENTO.md#autenticação-e-contas), inicie o back-end a partir da raiz do repositório.

```sh
mvn spring-boot:run
```

Em outro terminal, inicie o front-end.

```sh
cd frontend
npm ci
npm run dev
```

Acesse `http://localhost:5173` e entre com sua conta.

## Documentação

O [guia de desenvolvimento](docs/DESENVOLVIMENTO.md) reúne o protótipo navegável, os casos de uso, as histórias de usuário e a modelagem do projeto.

## Licença

Consulte a [licença do repositório](LICENSE).
