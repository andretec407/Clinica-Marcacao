# nassauTickets

Sistema de Controle de Atendimento para um Laboratório de Análises Clínicas.
Projeto Evolutivo de Front-end Frameworks (Ciência da Computação, 2026.2): AV1 (protótipo com dados locais) e AV2 (API + autenticação), no mesmo repositório.

## Problema e público

Em laboratórios, a retirada de senhas, a chamada de pacientes e o acompanhamento da fila costumam ser manuais e confusos.
O sistema atende três públicos:

- **Cliente do laboratório:** retira a senha (SP, SE ou SG) no totem e acompanha o painel de chamadas.
- **Paciente:** cria conta, solicita exames, envia o pedido médico e acompanha suas solicitações e notificações.
- **Atendente:** chama senhas, inicia e finaliza atendimentos, consulta relatórios, auditoria e usuários.

## Membros

| Nome | Matrícula | Papel | Contribuição |
|---|---|---|---|
| Polona Faustino dos Santos | 11033915 | Scrum Master | _(preencher)_ |
| André Carlos Ferreira de Lima | 01775590 | Documentador | _(preencher)_ |
| João Victor Rodrigues | 01849475 | Desenvolvedor-1 | _(preencher)_ |
| Niraldo Barbosa | 01797309 | Desenvolvedor-2 | _(preencher)_ |
| Tiago Barros da Silva | 01597841 | Testador | _(preencher)_ |

Equipe de 5 integrantes (escopo-base + 2 funcionalidades verticais, conforme o roteiro):

1. **Painel de indicadores e relatórios** com auditoria (`/relatorios`).
2. **Segundo perfil com área própria:** portal do paciente (`/paciente`) com solicitação de exames, anexo e notificações.

## Funcionalidades

- **Senhas SP/SE/SG:** numeração `AAMMDD-SP001`, sequência diária por tipo, alternância de prioridade, painel com as últimas 5 chamadas, segunda chamada e registro de não comparecimento.
- **Atendente:** ver fila, chamar próxima, chamar novamente, iniciar e finalizar atendimento.
- **Paciente:** cadastro, login, solicitação de exames com pedido médico, histórico e notificações.
- **Gestão:** relatórios, auditoria e cadastro de usuários atendentes.
- Regras completas: [regras de negócio](docs/requirements/regras-negocio.md) e [requisitos](docs/requirements/requisitos.md).

## Rotas da aplicação

| Rota | Acesso | Descrição |
|---|---|---|
| `/` | Público | Página inicial |
| `/login` | Público | Entrada de pacientes e atendentes |
| `/cadastro-paciente` | Público | Cadastro de paciente |
| `/totem` | Público | Emissão de senha |
| `/painel` | Público | Painel de chamadas (atualiza a cada 3 s) |
| `/paciente` | Protegida: PACIENTE | Portal do paciente |
| `/atendimento` | Protegida: ATENDENTE | Terminal de senhas (chamar, repetir, iniciar, finalizar) |
| `/fluxo` | Protegida: ATENDENTE | Fluxo clínico: solicitações, agendamento, fila, coleta e saída |
| `/relatorios` | Protegida: ATENDENTE | Relatórios e auditoria |
| `/usuarios` | Protegida: ATENDENTE | Gestão de usuários |

## Tecnologias

- **Front-end:** React 19, JavaScript, Vite 7, React Router 7, CSS tradicional e `fetch` (`frontend/`).
- **Back-end:** Spring Boot 3.5 (Java 17), Spring MVC, JdbcTemplate, MySQL 8, JWT (jjwt) e BCrypt (`backend-spring/`).

## Como executar

### Front-end (`frontend/`)

```powershell
Set-Location frontend
Copy-Item .env.example .env
npm install
npm run dev
```

Abre em `http://localhost:5174`. Variáveis (`frontend/.env.example`):

| Variável | Padrão | Uso |
|---|---|---|
| `VITE_API_URL` | `http://localhost:3000/api` | URL-base da API (centralizada em `src/services/api.js`) |
| `VITE_USE_DEMO` | `false` | `true` usa os dados de demonstração (contingência) |

### Back-end (`backend-spring/`)

Requisitos: Java 17 ou superior, Maven 3.9+ e MySQL 8 em execução.

```powershell
Set-Location backend-spring
Copy-Item .env.example .env
# edite o .env: DB_PASSWORD e JWT_SECRET (32 ou mais caracteres)
mvn spring-boot:run
```

Na primeira execução o Spring cria o banco e as tabelas (`src/main/resources/schema.sql`). Com `SEED_DEMO_USERS=true` ele também cria as contas de demonstração abaixo. O `.env.example` traz só placeholders; **nunca versione o `.env`**. Detalhes em [`backend-spring/README.md`](backend-spring/README.md).

Contas de demonstração (modo demonstração do front e `SEED_DEMO_USERS=true`):

| Perfil | E-mail | Senha |
|---|---|---|
| Atendente | `atendente@demo.local` | `Atendente123!` |
| Paciente | `paciente@demo.local` | `Paciente123!` |

Use só em desenvolvimento e troque no ambiente real.

## Dados e persistência

| Dado | Onde fica | Observação |
|---|---|---|
| Senhas, fila, usuários, solicitações, notificações, auditoria | Banco MySQL via API Spring Boot | Dados remotos (AV2) |
| `nassau_token` | `localStorage` | Token JWT da sessão; a senha nunca é guardada |
| `nassau_user` | `localStorage` | Nome, e-mail e perfil do usuário logado |
| `nassau_use_demo` | `localStorage` | Liga o modo demonstração |
| `nassau_demo_state` | `localStorage` | Dados do modo demonstração (para reiniciar, apague esta chave) |

Na AV1, os dados iniciais vinham de `src/Data/initialData.json` e as alterações eram gravadas no `localStorage` (`lab_agendamentos`, `lab_convenios`).

## Contrato da API (AV2)

URL-base: `VITE_API_URL` (padrão `http://localhost:3000/api`). Autenticação: `Authorization: Bearer <token>`. Erros: JSON com `message`.
Resposta do login/cadastro: `{ token, user: { id, name, email, role } }`.
O front trata `401` (sessão encerrada e volta ao login), `403` (mensagem de falta de permissão) e falha de rede (mensagem com "Tentar novamente").

| Operação | Método e rota | Perfil | No back-end Spring Boot |
|---|---|---|---|
| Verificar saúde | `GET /health` | Público | Sim |
| Cadastrar paciente | `POST /auth/register` | Público | Sim |
| Login | `POST /auth/login` | Público | Sim |
| Emitir senha | `POST /tickets` `{ type }` | Público | Sim |
| Consultar fila e últimas chamadas | `GET /queue` | Público | Sim |
| Chamar próxima | `POST /calls/next` `{ counter }` | ATENDENTE | Sim |
| Chamar novamente | `POST /calls/:id/repeat` | ATENDENTE | Sim |
| Iniciar / finalizar atendimento | `POST /tickets/:id/start`, `POST /tickets/:id/finish` | ATENDENTE | Sim |
| Resumo, senhas e auditoria | `GET /reports/summary`, `/reports/tickets`, `/reports/audit` | ATENDENTE | Sim |
| Listar / criar usuários | `GET /users`, `POST /users` | ATENDENTE | Sim |
| Solicitar exames (com anexo) | `POST /appointments` (multipart) | PACIENTE | Sim |
| Minhas solicitações | `GET /appointments/mine` | PACIENTE | Sim |
| Notificações | `GET /patient/notifications` | PACIENTE | Sim |
| Relatório clínico | `GET /reports/clinic?period=` | ATENDENTE | Sim |
| Detalhe e documento da solicitação | `GET /appointments/:id`, `GET /appointments/:id/document` | PACIENTE/ATENDENTE | Sim |
| Marcar notificação como lida | `PATCH /patient/notifications/:id/read` | PACIENTE | Sim |
| Fluxo clínico da equipe | `GET /staff/dashboard`, `/staff/queue`, `/staff/requests`, `/staff/search`; `POST /staff/queue/call-next`; `POST /staff/appointments/:id/{approve,confirm,arrive,start,collection/start,collection/finish,finish,exit,no-show,cancel}` | ATENDENTE | Sim |

## Evolução da AV1 para a AV2

| Aspecto | Situação na AV1 | Evolução na AV2 | Evidência |
|---|---|---|---|
| Dados | JSON local (`initialData.json`) + `localStorage` | API própria (`fetch`), com contingência local | `frontend/src/services/api.js`, `demoApi.js` |
| Autenticação | Perfil simples sem login | Login, sessão restaurada, rotas protegidas e logout | `AuthContext.jsx`, `ProtectedRoute.jsx`, `Login.jsx` |
| Estados da interface | Lista e vazio | Carregamento, vazio, erro e "Tentar novamente"; tratamento de 401/403 | `ErrorAlert.jsx`, `Loading.jsx`, páginas |
| Organização | Estrutura inicial na raiz | `frontend/` com `components`, `pages`, `services`, `context` | pastas de `frontend/src` |

## Limitações e contingência

- Se a API cair, a interface mostra uma mensagem clara e a opção **Usar dados de demonstração**. Esse modo usa dados locais (`demoApi.js`) com a mesma estrutura da API e serve só para apresentar a interface; ele não substitui a integração.
- No modo demonstração, o cadastro de paciente não está disponível e nada é enviado ao servidor.
- O pedido médico fica em disco no servidor (`uploads/`, fora do Git), com limite de 5 MB e só PDF, PNG ou JPG.
- O atendimento por senhas (SP/SE/SG) só funciona entre 07:00 e 17:00 (horário de Recife); para testar fora do expediente use `ENFORCE_BUSINESS_HOURS=false`.

## Uso de inteligência artificial

> **Equipe, completar antes de entregar.** Registre todo uso relevante de IA (ferramenta, para quê e o que foi revisado/testado). O professor pode perguntar sobre isso na apresentação.

- Claude (Anthropic): comparação do projeto com o roteiro da disciplina e sugestões de ajustes; geração do código de tratamento de erros (401/403, falha de rede), estados de carregamento, botão "Tentar novamente", ligação do modo demonstração e reorganização do README. _(A equipe deve confirmar quem revisou e testou cada parte.)_
- _(Adicionar outros usos, se houver.)_

## Branches e versionamento

A entrega acadêmica mantém as branches `dev` e `main`, integrando `dev` em `main` por merge.
Cada entrega tem uma tag no commit avaliado: `entrega-av1` e `entrega-av2`.

## Documentação

Requisitos, regras, modelo de dados, mockups e diagramas estão em `docs/`, incluindo segurança, LGPD e acessibilidade.
