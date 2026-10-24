# Controle Financeiro Pessoal

Aplicação para importar extratos e faturas do **Nubank** e do **Itaú**, classificar transações
(categorias, tags e regras automáticas), controlar **orçamentos** com **alertas por e-mail** e
acompanhar tudo em **dashboards**.

| Camada   | Tecnologias |
|----------|-------------|
| Backend  | Java 21, Spring Boot 4.1 (Web MVC, Data JPA, Security/JWT, Validation, Mail, Scheduling), Flyway, MapStruct, Lombok, springdoc-openapi, Apache POI, Commons CSV |
| Banco    | PostgreSQL 17 |
| Frontend | Next.js 16 (App Router), React 19, TypeScript strict, Tailwind CSS 4, componentes no padrão shadcn/ui (Radix), TanStack Query, React Hook Form + Zod, Recharts |
| Infra    | Produção: **Vercel** (frontend), **Render** (API em Docker), **Supabase** (Postgres) · CI/CD no GitHub Actions · Local: Docker Compose (Postgres, backend, frontend, Mailpit) |
| Testes   | JUnit 5, Mockito, Testcontainers, GreenMail · Vitest + Testing Library |

---

## Como rodar

### Com Docker (recomendado)

Pré-requisito: Docker Desktop (ou Docker Engine + Compose v2).

```bash
cp .env.example .env
# gere um segredo e coloque em JWT_SECRET no .env:
openssl rand -base64 48

docker compose up --build
```

| Serviço | URL |
|---------|-----|
| App (frontend) | http://localhost:3000 |
| API | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Health check | http://localhost:8080/actuator/health |
| **Mailpit** (caixa de e-mails de teste) | http://localhost:8025 |

Primeiros passos: **Criar conta → Contas** (cadastre a conta do banco, ex.: "Itaú conta corrente")
**→ Adicionar cartão** nessa conta (ex.: "Itaú Personnalité", com fechamento e vencimento) **→
Importar faturas** no próprio cartão (selecione vários CSV/XLSX de uma vez) → confira as
pré-visualizações → confirme → veja o **Dashboard**.

### Desenvolvimento local (sem containerizar o app)

```bash
# Postgres e Mailpit em containers
docker compose up postgres mailpit

# Backend (perfil dev; JDK 21)
cd backend
./mvnw spring-boot:run        # ou: mvn spring-boot:run

# Frontend (Node 22+)
cd frontend
npm install
npm run dev                   # http://localhost:3000, com /api repassado para :8080
```

> No Windows, se o `java` do PATH não for o 21: `set JAVA_HOME=C:\Program Files\Java\jdk-21`.

### Testes e qualidade

```bash
cd backend
mvn test          # testes unitários (parsers, regras, alertas, orçamento, JWT...)
mvn verify        # + testes de integração (*IT) com Testcontainers (exige Docker) + Spotless
mvn spotless:apply

cd frontend
npm run lint && npm run typecheck && npm test && npm run build
npm run format    # Prettier
```

---

## Variáveis de ambiente

Todas têm padrão para desenvolvimento, **exceto `JWT_SECRET` em produção**. Nenhum segredo fica no
código. Veja `.env.example`.

| Variável | Padrão | Descrição |
|----------|--------|-----------|
| `JWT_SECRET` | — (obrigatória no perfil `prod`) | Segredo HMAC em base64, ≥ 32 bytes |
| `ADMIN_EMAILS` | vazio | E-mails dos administradores (separados por vírgula). Entram sem aprovação e aprovam os novos cadastros |
| `JWT_ACCESS_TTL` | `15m` | Validade do access token |
| `REFRESH_TOKEN_TTL` | `7d` | Validade do refresh token (cookie httpOnly) |
| `REFRESH_COOKIE_SECURE` | `false` (dev) / `true` (prod) | Cookie só via HTTPS |
| `DB_URL` / `DB_USER` / `DB_PASSWORD` | `jdbc:postgresql://localhost:5432/fincontrol`, `fincontrol`, `fincontrol` | Banco |
| `DB_POOL_SIZE` | `10` | Máximo de conexões do Hikari (use `5` com o pooler do Supabase) |
| `PORT` / `SERVER_PORT` | `8080` | Porta HTTP da API (`PORT` é a que o Render informa) |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:3000` | Origens permitidas (separadas por vírgula) |
| `SMTP_HOST` / `SMTP_PORT` | `localhost` / `1025` | Servidor SMTP (Mailpit no compose) |
| `SMTP_USERNAME` / `SMTP_PASSWORD` / `SMTP_AUTH` / `SMTP_STARTTLS` | vazio / `false` | Para SMTP real (ex.: Gmail, SES) |
| `MAIL_FROM` | `Controle Financeiro <nao-responda@fincontrol.local>` | Remetente |
| `APP_URL` | `http://localhost:3000` | Usado nos links dos e-mails |
| `ALERTS_CRON` | `0 0 8 * * *` | Job diário de alertas (cron Spring, 6 campos) |
| `APP_TIMEZONE` | `America/Sao_Paulo` | Fuso para "hoje"/"mês atual" e para o job |
| `UPLOAD_MAX_SIZE` | `5MB` | Tamanho máximo do arquivo de extrato |
| `SPRING_PROFILES_ACTIVE` | `dev` (local) / `prod` (compose) | `prod` ativa logs JSON estruturados |
| `BACKEND_URL` (frontend) | `http://localhost:8080` | Destino do proxy `/api` do Next.js (definido no build) |

### E-mails e Mailpit

Em desenvolvimento os e-mails vão para o **Mailpit**, um SMTP falso: abra http://localhost:8025 para
vê-los. Em **Configurações** há o botão **"Enviar e-mail de teste"**. Para usar um SMTP real, defina
as variáveis `SMTP_*` no `.env`.

---

## Deploy (Supabase + Render + Vercel)

```
navegador ──HTTPS──> Vercel (Next.js) ──rewrite /api──> Render (Spring Boot) ──JDBC/SSL──> Supabase (Postgres)
```

O navegador só fala com a Vercel. O rewrite `/api` do Next repassa as chamadas à API, então o cookie
`SameSite=Strict` do refresh token continua funcionando. O Supabase é usado **apenas como
Postgres gerenciado**: autenticação e regras continuam no Spring, e as migrations Flyway rodam no
start da API.

### 1. Supabase

1. Crie o projeto na região **East US (N. Virginia) / us-east-1**, a mesma do Render.
2. Em **Connect → Session pooler**, copie host, porta (5432) e usuário (`postgres.<project-ref>`).
   Não use o *transaction pooler* (porta 6543), que é incompatível com prepared statements do
   JDBC/Flyway. Também não use a conexão direta, que só funciona por IPv6.
3. Monte o `DB_URL`:
   `jdbc:postgresql://aws-0-us-east-1.pooler.supabase.com:5432/postgres?sslmode=require`
4. O callback Flyway `db/migration/afterMigrate.sql` roda a cada start, liga RLS em todas as
   tabelas de `public` (inclusive as criadas depois) e revoga os acessos de `anon`/`authenticated`,
   então nada fica exposto pela Data API. Se quiser, desligue também a Data API em
   **Project Settings → Data API**.

### 2. Render (API)

1. **New → Blueprint** apontando para este repositório. O `render.yaml` cria o serviço
   `fincontrol-api` (Docker, health check em `/actuator/health`, auto-deploy desligado).
2. Preencha as variáveis marcadas como `sync: false`: `DB_URL`, `DB_USER`, `DB_PASSWORD`,
   `JWT_SECRET` (`openssl rand -base64 48`), `ADMIN_EMAILS` (seu e-mail), `APP_URL` e `CORS_ALLOWED_ORIGINS` (URL da Vercel) e
   `SMTP_*`/`MAIL_FROM` (SMTP real, ex.: Resend, Brevo ou Gmail com senha de app).
3. No plano gratuito a API **hiberna** após ~15 min sem uso. A primeira requisição depois disso
   leva cerca de 1 minuto, e o job diário de alertas só roda com a API acordada (o workflow
   `wake-api.yml` cuida disso).

### 3. Vercel (frontend)

1. Importe o repositório com **Root Directory = `frontend`**. O `vercel.json` desliga os deploys
   automáticos por git, porque quem publica é o GitHub Actions.
2. Em **Settings → Environment Variables (Production)**, defina
   `BACKEND_URL=https://fincontrol-api.onrender.com` (a URL do serviço no Render). Ela é lida no
   build.

### 4. GitHub Actions (CI/CD)

`.github/workflows/ci-cd.yml`:

| Evento | O que roda |
|--------|-----------|
| Pull request | Backend `mvn verify` (unitários + ITs com Testcontainers + Spotless) e frontend (lint, typecheck, Prettier, Vitest, build) |
| Push na `main` | O mesmo e, se passar: **deploy da API no Render** (o commit testado; espera ficar `live`) → **deploy do frontend na Vercel** |

Em **Settings → Environments → `production`**, cadastre os secrets:

| Secret | Onde obter |
|--------|-----------|
| `RENDER_API_KEY` | Render → Account Settings → API Keys |
| `RENDER_SERVICE_ID` | ID `srv-...` na URL do serviço no Render |
| `VERCEL_TOKEN` | Vercel → Account Settings → Tokens |
| `VERCEL_ORG_ID` / `VERCEL_PROJECT_ID` | `.vercel/project.json`, gerado por `npx vercel link` dentro de `frontend/` |

Para o `wake-api.yml`, crie a **variável** de repositório `API_URL` (ex.:
`https://fincontrol-api.onrender.com`).

Recomendado: proteja a `main` exigindo os checks **Backend** e **Frontend** antes do merge.

---

## Funcionalidades

- **Cadastro com aprovação**: quem se cadastra fica **pendente** e só consegue entrar depois que um
  administrador aprova em **Usuários** (menu visível só para admins). Os admins recebem um e-mail a
  cada novo cadastro, e o usuário recebe outro quando é aprovado. O admin também pode recusar ou
  bloquear alguém, o que encerra as sessões abertas. Os administradores são os e-mails listados em
  `ADMIN_EMAILS`: eles entram sem aprovação e, se já tiverem conta, são promovidos no próximo start.
  Contas que já existiam antes desta funcionalidade continuam aprovadas.

- **Contas e cartões**: primeiro a conta corrente do banco; depois, dentro dela, os **cartões de
  crédito** (final, dias de fechamento e vencimento), que herdam o banco da conta. Cada cartão tem o
  atalho **Importar faturas**. Uma conta com cartões vinculados não pode ser excluída. O apelido
  aparece em todo o app.
- **Importação** OFX (qualquer banco), CSV do Nubank (conta e cartão), CSV de fatura do Itaú e
  XLS/XLSX do Itaú (conta e cartão):
  - **vários arquivos de uma vez** (ex.: 12 faturas do ano): cada um gera sua pré-visualização, que
    pode ser revisada individualmente ou confirmada em conjunto ("Confirmar todas");
  - **pré-visualização** editável (tipo, categoria e tags por linha, pular linhas) antes de gravar;
  - **deduplicação** por hash (conta + data + valor + descrição normalizada + id do banco + índice
    de ocorrência). Reimportar o mesmo arquivo não duplica nada, e duas compras idênticas no mesmo
    dia continuam distintas;
  - **parcelas** ("ALURA 09/12", "Smiles01/12", "Parcela 3/10") extraídas como metadado;
  - **competência**: compras no cartão contam no mês de **vencimento da fatura** (data detectada
    pelo nome do arquivo, como `fatura-20250611.csv`, pela célula "Vencimento" da planilha
    "Fatura Paga" do Itaú, ou informada na tela);
  - na planilha "Fatura Paga" do Itaú, a coluna **Parcelamento** ("02/10") vira o número da
    parcela, e lançamentos de cartões físicos e virtuais da mesma fatura entram no mesmo cartão;
  - **transferências internas** (pagamento de fatura, aplicação/resgate, Pix entre contas
    próprias) ficam fora dos relatórios. São detectadas por padrões configuráveis e por pareamento
    automático entre contas do usuário;
  - resumo final (importadas, duplicadas, com erro, puladas) e **desfazer importação**.
- **Categorias** hierárquicas (2 níveis) com cor e ícone, **tags** livres, edição individual e
  **em lote**.
- **Regras** "se a descrição contém X → categoria Y + tags Z" (ou regex), com prévia de quantas
  transações casam e reaplicação. Depois de uma classificação manual, o app sugere criar uma regra.
- **Orçamentos** mensais (geral e por categoria) com barras verde/amarelo/vermelho.
- **Alertas por e-mail** em limiares configuráveis (padrão 80% e 100%), após cada importação e num
  job diário. São idempotentes (`budget_alert_log`) e assíncronos, com template Thymeleaf.
- **Dashboard** com filtros de período (mês atual, 3/6/12 meses, personalizado) e conta; KPIs
  (receitas, despesas, saldo, fatura atual dos cartões); roscas por categoria; barras por tag;
  evolução mensal; maiores gastos; orçamentos. **Clicar** numa fatia ou barra abre as transações
  filtradas. Agregações feitas no banco.
- **Transações**: busca, filtros (conta, categoria, tag, tipo, período, valor), ordenação,
  paginação, lançamento manual e exportação CSV (Excel pt-BR).
- **UI**: modo claro/escuro, "ocultar valores", sidebar recolhível no mobile, navegação por
  teclado, contraste WCAG AA, valores em R$ com sinal e cor.

---

## Arquitetura

```
/backend   com.fincontrol.{auth, user, account, category, tag, transaction,
                           importing, rule, budget, alert, dashboard, shared}
/frontend  src/app/(auth) · src/app/(app)/* · src/components · src/lib/api (cliente tipado)
```

- Camadas **controller → service → repository** por domínio; a API expõe só DTOs (`record`), com
  MapStruct onde há mapeamento.
- **Isolamento por usuário**: toda consulta filtra pelo `userId` do JWT (testado em ITs).
- Erros no formato **Problem Details (RFC 9457/7807)** via `@RestControllerAdvice`, com mensagens em
  pt-BR.
- **Auth**: access token JWT curto (em memória no browser) + refresh token opaco, com rotação, em
  cookie `httpOnly; SameSite=Strict`. Reutilizar um refresh token já usado derruba todas as sessões.
  Senhas com BCrypt. O Next.js faz proxy de `/api`, então o browser só fala com uma origem.
- Valores monetários: `BigDecimal` / `NUMERIC(19,2)`, trafegando como **string** no JSON.
- Uploads: limite de tamanho e verificação de **conteúdo × extensão** (assinatura binária).

### Modelo de dados

```mermaid
erDiagram
  app_user ||--o{ account : possui
  app_user ||--o{ category : possui
  app_user ||--o{ tag : possui
  app_user ||--o{ classification_rule : possui
  app_user ||--o{ budget : possui
  app_user ||--|| user_settings : tem
  app_user ||--o{ refresh_token : tem
  account ||--o{ transaction : contem
  account ||--o{ import_batch : recebe
  import_batch ||--o{ import_batch_item : "pre-visualiza"
  import_batch |o--o{ transaction : gera
  category |o--o{ category : "pai de"
  category |o--o{ transaction : classifica
  transaction }o--o{ tag : transaction_tag
  classification_rule }o--o{ tag : rule_tag
  classification_rule }o--o| category : define
  budget }o--o| category : limita
  budget ||--o{ budget_alert_log : registra
  transaction |o--o| transaction : "par de transferencia"

  app_user {
    uuid id PK
    string email UK
    string password_hash
  }
  account {
    uuid id PK
    string type
    string bank
    string nickname
    smallint closing_day
    smallint due_day
  }
  transaction {
    uuid id PK
    date transaction_date
    date competence_date
    numeric amount
    string kind
    string dedup_hash
    smallint installment_number
    smallint installment_total
  }
  category {
    uuid id PK
    uuid parent_id FK
    string name
    string type
    string color
    string icon
  }
  budget {
    uuid id PK
    uuid category_id FK
    numeric amount
  }
  budget_alert_log {
    uuid budget_id FK
    char year_month
    int threshold
  }
  classification_rule {
    uuid id PK
    string pattern
    string match_type
    int priority
    bool mark_as_transfer
  }
  import_batch {
    uuid id PK
    string status
    date invoice_due_date
  }
```

Índices principais: `transaction (user_id, competence_date)`, `(user_id, account_id,
competence_date)`, `(user_id, category_id)`, único `(account_id, dedup_hash)` e GIN trigram em
`description`. As migrations ficam em `backend/src/main/resources/db/migration` (`V1` = schema,
`V2` = catálogo de categorias padrão, copiado para cada usuário no cadastro).

**Tipos de transação**: `EXPENSE` (despesa; estornos no cartão são despesas com valor positivo e
abatem o gasto), `INCOME` (receita) e `INTERNAL_TRANSFER` (fora de receitas e despesas).

---

## Como adicionar um novo banco ou formato

A importação usa o **Strategy Pattern**: `StatementParser` + `ParserFactory`. Um banco novo não
exige mudar código existente.

1. **Enum**: adicione o banco em `account/Bank.java` (e no `CHECK` de `account.bank`, em uma nova
   migration `V3__...sql`). No frontend, acrescente-o em `BANK_LABEL` e no `BankBadge`.
2. **CSV ou planilha**: declare o layout em `backend/src/main/resources/import-layouts.yml`:

   ```yaml
   app.import.layouts:
     meubanco-account-csv:
       delimiter: ";"
       date-formats: [dd/MM/yyyy]
       decimal-separator: ","
       sign: AS_IS            # ou INVERTED quando positivo = compra
       columns:
         date: [Data, Data Lançamento]
         description: [Histórico, Descrição]
         amount: [Valor]
         bank-id: [Id]        # opcional, melhora a deduplicação
   ```

   E crie o parser (só isto):

   ```java
   @Component
   public class MeuBancoAccountCsvParser extends LayoutCsvParser {
     private static final ParserKey KEY =
         new ParserKey(Bank.MEUBANCO, AccountType.CHECKING, StatementFormat.CSV);
     public MeuBancoAccountCsvParser(ImportProperties p) { super(p, "meubanco-account-csv"); }
     @Override public boolean supports(ParserKey key) { return KEY.equals(key); }
   }
   ```

   Para XLS/XLSX, estenda `LayoutSpreadsheetParser`: a linha de títulos é localizada sozinha. Para
   formatos diferentes, implemente `StatementParser` diretamente. **OFX já funciona para qualquer
   banco.**
3. **Teste**: coloque um arquivo **anonimizado** em `backend/src/test/resources/fixtures/<banco>/` e
   escreva um teste como `CsvParsersTest`, usando `TestLayouts.load()`, que carrega o yml real.

Quando um banco **mudar o layout**, normalmente basta incluir os novos nomes de coluna em
`import-layouts.yml`. Os padrões de transferência interna (`internal-transfer-patterns`) também
ficam lá.

### Arquivos de exemplo

`backend/src/test/resources/fixtures/` traz arquivos **anonimizados** de cada formato suportado:
CSV de conta e de fatura do Nubank, CSV de fatura do Itaú, XLS/XLSX de conta e de fatura do Itaú
(inclusive a planilha "Fatura Paga") e
OFX (SGML/Windows-1252 e XML/UTF-8). Eles servem tanto para os testes quanto para experimentar a
importação pela tela.

> A pasta `/samples` (extratos reais) está no `.gitignore` e **nunca** deve ser versionada.
> Extratos de conta do Itaú em **PDF** não são suportados: exporte em OFX ou XLS pelo internet
> banking.
