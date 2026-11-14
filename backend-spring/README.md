# nassauTickets — back-end (Spring Boot)

API REST do sistema de controle de atendimento do laboratório. Java 17, Spring Boot 3.5, Spring MVC, JdbcTemplate, MySQL 8, JWT e BCrypt.

## Como executar

Requisitos: Java 17+, Maven 3.9+ e MySQL 8 rodando.

```powershell
Copy-Item .env.example .env
# edite o .env: DB_PASSWORD e JWT_SECRET (32 ou mais caracteres)
mvn spring-boot:run
```

- A API sobe em `http://localhost:3000/api` (porta em `PORT`).
- Na primeira execução o banco e as tabelas são criados por `src/main/resources/schema.sql`.
- Se você já criou o banco `nassau_tickets` com o `schema.sql` antigo (pasta `backend/sql`), apague-o antes (`DROP DATABASE nassau_tickets;`). O modelo mudou e segue `docs/mer/`.
- `SEED_DEMO_USERS=true` cria `atendente@demo.local` / `Atendente123!` e `paciente@demo.local` / `Paciente123!` quando não existirem.
- Testes: `mvn test`.

## Variáveis (`.env`)

| Variável | Padrão | Uso |
|---|---|---|
| `PORT` | `3000` | Porta da API |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | `localhost`, `3306`, `nassau_tickets`, `root`, vazio | Conexão MySQL |
| `JWT_SECRET` | **obrigatória** | Chave de assinatura dos tokens (o app não inicia sem ela) |
| `CORS_ORIGIN` | `http://localhost:5174` | Origem(ns) do front-end, separadas por vírgula |
| `ENFORCE_BUSINESS_HOURS` | `true` | `false` libera emitir/chamar senhas fora das 07:00–17:00 |
| `SEED_DEMO_USERS` | `false` | Cria as contas de demonstração |
| `UPLOAD_DIR` | `uploads/medical-orders` | Pasta dos pedidos médicos |

Valores com `\` ou `#` no `.env` podem ser lidos errado; prefira senhas sem esses caracteres.

## Estrutura

```
src/main/java/br/com/nassautickets/
  security/   JWT, @Auth (rota protegida + perfil), CORS e BCrypt
  auth/       login, cadastro de paciente, usuários e seed de demonstração
  queue/      senhas SP/SE/SG, painel e chamadas
  clinic/     solicitações do paciente, fluxo clínico da equipe e pedido médico
  report/     relatórios (senhas e fluxo clínico) e auditoria
  common/     erros em JSON {"message": "..."}, CPF e helpers
```

## Segurança

- Rotas protegidas usam `@Auth(roles = ...)`: sem token a API responde `401`; com perfil sem permissão, `403`.
- Senhas com BCrypt (custo 12); token JWT de 8 horas.
- Nenhum segredo no código: banco e `JWT_SECRET` vêm do `.env` (fora do Git).
- O paciente só acessa as próprias solicitações; o pedido médico só é baixado por ele ou pela equipe.

## Contrato

Veja a tabela "Contrato da API" no README da raiz. Os erros seguem `{"message": "..."}` com os códigos 400, 401, 403, 404, 409 e 503.
