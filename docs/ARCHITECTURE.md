# Devorador — Arquitetura e Stack Técnica

> Documento de arquitetura evolutiva. Reflete as decisões revisadas (ronda 2) e os caminhos de migração.

## Visão geral

Monolito **full SSR** (server-side rendering). Sem SPA, sem API REST separada. Interatividade pontual via **HTMX**. O servidor é a única fonte de verdade e renderiza todo o HTML.

**Princípio-chave:** a camada de `Service` é **agnóstica de UI** desde o dia 1. Ela não sabe se é chamada por um `@Controller` (Thymeleaf) ou um `@RestController` (futuro SPA). Isso é o seguro que permite uma migração SPA trivial se o HTMX se mostrar complexo demais.

```
┌─────────────────────────────────────────────────────────────┐
│                         Browser                              │
│         HTML (Thymeleaf) + HTMX + Tailwind (CSS)             │
└───────────────────────┬─────────────────────────────────────┘
                        │ HTTP (HTML fragments p/ HTMX)
                        ▼
┌─────────────────────────────────────────────────────────────┐
│                   Spring Boot App (monolito)                 │
│                                                              │
│  @Controller ──▶ Service ──▶ Repository (JPA)                │
│  (Thymeleaf)      │                                          │
│                   ├── Jsoup (scrape de metadata)             │
│                   ├── HTTP client → Playwright micro-service │
│                   │       (fallback p/ SPAs)                 │
│                   ├── LLM client (IA tagging)                │
│                   ├── @Scheduled (digest)                    │
│                   └── Webhook client (outbound)              │
│                                                              │
│  @RestController (v2 SPA) ──▶ Service  ← mesma camada!       │
└───────────────────────┬─────────────────────────────────────┘
                        │ JDBC
                        ▼
┌─────────────────────────────────────────────────────────────┐
│               SQLite (arquivo em volume Docker)              │
│         Tabelas + FTS5 (full-text search, Fase 8)            │
└─────────────────────────────────────────────────────────────┘
                            │
                            │  (fallback de scrape)
                            ▼
┌─────────────────────────────────────────────────────────────┐
│         Micro-serviço Playwright (container separado)        │
│   POST /render?url=... → HTML renderizado (JS executado)     │
└─────────────────────────────────────────────────────────────┘
```

## Stack técnica — Fase atual (VPS + Docker)

### Linguagem e framework
| Componente | Tecnologia | Versão | Por quê |
|------------|------------|--------|---------|
| Linguagem | Java | 21 | LTS, records, pattern matching, virtual threads (futuro p/ scrape concorrente) |
| Framework | Spring Boot | 3.5.x | Stack preferida do autor, maturidade |
| Build | Maven | wrapper incluso | Já configurado no projeto |
| Template engine | Thymeleaf | inclusa no starter | Objetivo de aprendizado |
| Interatividade | HTMX | 2.x | Server-driven, sem build JS |
| CSS | Tailwind CSS | CDN (depois build) | Objetivo de aprendizado; CDN no início p/ simplicidade |

### Persistência
| Componente | Tecnologia | Por quê |
|------------|------------|---------|
| ORM | Spring Data JPA + Hibernate | Já configurado |
| Banco | SQLite | Single-file, sem servidor, perfeito p/ VPS pequena |
| Dialect | hibernate-community-dialects | Necessário p/ SQLite (já no pom) |
| Migrations | Flyway | Versionamento de schema (a adicionar) |
| Busca full-text | SQLite FTS5 | Nativo, sem infra extra (Fase 8) |

### Bibliotecas auxiliares (a adicionar)
| Biblioteca | Uso | Maven coord |
|------------|-----|-------------|
| Jsoup | Scrape de HTML / metadata de artigos (default) | `org.jsoup:jsoup` |
| Flyway | Migrations de schema | `org.flywaydb:flyway-core` |
| Flexmark | Render de markdown das Notes (server-side) | `com.vladsch.flexmark:flexmark-all` |
| Spring Boot Mail | Envio de digest por email | `spring-boot-starter-mail` |
| Springdoc OpenAPI | Gerar spec OpenAPI (preparação v2 SPA) | `org.springdoc:springdoc-openapi-starter-webmvc-ui` |
| LLM client | IA tagging (OpenAI/Anthropic/Gemini via HTTP) | `Spring RestClient` (nativo, sem dep extra) |

### Micro-serviço Playwright (scrape de SPAs)
| Componente | Tecnologia | Por quê |
|------------|------------|---------|
| Runtime | Node.js 20+ | Playwright tem melhor suporte em Node |
| Framework | Express (mínimo) ou Fastify | Endpoint único `POST /render` |
| Browser engine | Playwright (Chromium headless) | Executa JS, resolve SPAs |
| Container | Docker (imagem própria) | Isolamento, escala independente |

> O Spring chama o Playwright via HTTP. Se o micro-serviço estiver fora do ar, o Devorador continua funcionando (Jsoup cobre a maioria).

### Infraestrutura
| Componente | Tecnologia | Por quê |
|------------|------------|---------|
| Container | Docker (Dockerfile) | Deploy reproduzível |
| Orquestração local | Docker Compose | App + Playwright + volume + backup |
| Reverse proxy | Caddy | TLS automático, config simples |
| Banco | SQLite em volume Docker | Persistência entre deploys |
| Backup | Cron + `sqlite3 .backup` | Snapshot consistente |

### Observabilidade
| Componente | Tecnologia | Por quê |
|------------|------------|---------|
| Logs | SLF4J + Logback (padrão Spring) | Estruturado em JSON no futuro |
| Healthcheck | Spring Boot Actuator | `/health` p/ Docker |
| Métricas | (futuro) Micrometer + Prometheus | Quando fizer sentido |

---

## Modelo de dados (revisado)

```
Article
├── id (PK)
├── url (canônica, unique)          ← normalizada e dedup
├── urlOriginal (a que o usuário colou)
├── titulo
├── autor
├── dominio
├── wordCount
├── tempoLeituraMinutos
├── readDate (obrigatório)          ← quando o usuário leu
├── archived (bool, default false)  ← só pra "tirar da vista"
├── nota (1-5, nullable)
├── review (text markdown, nullable)
├── createdAt
├── metadataFetchError (bool)       ← scrape falhou, permite edição manual
└── categoria_id (FK, nullable)

Categoria
├── id (PK)
├── path (ex: "backend/spring/security")  ← hierárquico
├── nome
└── pai_id (FK, self, nullable)

Tag
├── id (PK)
└── nome (unique, lowercase)         ← catálogo predefinido pelo usuário

ArticleTag (join)
├── article_id (FK)
└── tag_id (FK)

Note
├── id (PK)
├── article_id (FK)
├── conteudo (markdown, até 10000 chars)
├── createdAt
└── updatedAt
```

> **Cortado vs. versão anterior:** sem estados (BACKLOG/READING/etc), sem `readingStartedAt`/`readAt`/`archivedAt` múltiplos, sem `prioridade`, sem `score`, sem `stale`, sem `Highlight`, sem `ArticleSnapshot`.

---

## Padrões de arquitetura

### Camadas (com discipline agnóstica)
```
┌──────────────────────────────────────────────┐
│  Web Layer                                    │
│  @Controller (Thymeleaf)   @RestController*  │  ← *v2 SPA
│  DTOs / View Models                          │
└──────────────────┬───────────────────────────┘
                   │ chama
                   ▼
┌──────────────────────────────────────────────┐
│  Service Layer  (AGNÓSTICA DE UI)             │
│  @Service                                     │
│  - ArticleService                             │
│  - TagService                                 │
│  - ScrapeService (Jsoup + Playwright fallback)│
│  - IaTaggingService (LLM)                     │
│  - NoteService                                │
│  - DigestService                              │
│  Regras de negócio vivem AQUI, não no controller│
└──────────────────┬───────────────────────────┘
                   │ chama
                   ▼
┌──────────────────────────────────────────────┐
│  Repository Layer (JPA)                       │
│  JpaRepository interfaces                     │
└──────────────────────────────────────────────┘
```

**Regra de ouro:** nenhum `@Controller` ou `@RestController` acessa `Repository` diretamente. Todo acesso passa por `Service`. Isso garante que adicionar a camada REST na v2 é só criar controllers novos.

### HTMX — convenções
- Endpoints HTMX retornam **fragmentos HTML** (não página inteira)
- Distinguir via header `HX-Request: true` ou sufixo `/frag`
- Ex: `POST /articles/{id}/tags` → retorna `<div>` atualizado com as tags
- Sempre incluir `HX-Trigger` para eventos que precisam atualizar outras partes da UI

### Scheduler
- `@Scheduled` jobs no service layer
- Jobs: digest semanal
- Configurado via `@EnableScheduling`

### Tratamento de erros
- `@ControllerAdvice` global
- Páginas de erro Thymeleaf (`error/4xx.html`, `error/5xx.html`)
- HTMX: retornar fragmento de erro inline (não página inteira)

---

## Scrape de conteúdo (Jsoup + Playwright)

### Fluxo de coleta
```
1. Usuário cola URL
2. Normaliza URL (resolve redirects, canonical, remove tracking params)
3. Tenta Jsoup:
     - Fetch HTML (timeout 10s)
     - Extrai metadata (og:title, author, word count, etc.)
     - Se wordCount >= LIMIAR (ex: 100) → SUCESSO, segue
     - Se wordCount < LIMIAR ou fetch falhou → passo 4
4. Fallback Playwright micro-serviço:
     - POST http://playwright-svc:3000/render { url }
     - Recebe HTML renderizado (JS executado)
     - Repassa o HTML pro Jsoup fazer o parse de metadata
5. Se ambos falharem → salva Article com metadataFetchError=true,
   permite edição manual do título
```

### Por que esse design
- **Jsoup é instantâneo e grátis** — cobre blogs Medium, Dev.to, Ghost, WordPress, Hugo, Jekyll (fazem SSR por SEO)
- **Playwright resolve SPAs** (React/Vue/Angular client-side) — mas é pesado, por isso é fallback
- **Isolamento em container** — Playwright roda separado, pode escalar/reiniciar sem afetar o app
- **Graceful degradation** — app nunca quebra se o Playwright estiver fora

---

## Caminho de evolução

### v2 SPA (após deploy VPS estável)
1. Adicionar `springdoc-openapi` → gera spec OpenAPI automaticamente a partir dos controllers
2. Criar `@RestController` que **reutiliza os mesmos Services** (sem duplicar lógica)
3. Frontend React/Next consome a API REST
4. Thymeleaf pode continuar rodando em paralelo (rotas `/app/*` SPA, `/` SSR) ou ser desativado
5. IA acelera: a partir do spec OpenAPI, gera types + API client + components boilerplate

> **Gatilho antecipado:** se uma interação específica ficar complexa demais em HTMX durante as fases SSR, **migrar naquele ponto** — não esperar a v2. A disciplina "services agnósticos" torna a saída barata. Ver observação em `DECISION-LOG.md`.

### Migração para AWS (após v2 SPA, estudo)
Progressiva, componente por componente. Cada passo é independente.

| Estágio | O quê muda | Custo estimado |
|---------|-----------|----------------|
| 1 — Lift & shift | Container no ECS Fargate; SQLite → RDS Postgres | ~$21/mês |
| 2 — Storage | Snapshots descartados (não há mais); backups do DB → S3 | ~$0.03/mês |
| 3 — Scrape assíncrono | Playwright → Lambda (container image) + SQS | ~$0 (free tier) |
| 4 — IA tagging | LLM via Bedrock ou Lambda + API externa | Variável (uso) |
| 5 — Agendamento | `@Scheduled` → EventBridge + Lambda | ~$1/mês |
| 6 — Busca avançada | FTS5 → OpenSearch (só se base crescer muito) | ~$45-60/mês |
| 7 — Auth | Spring Security session → Cognito | $0 (free tier) |

> **Recomendação:** parar no Estágio 3 (~$21/mês). OpenSearch só vale se a base passar de ~100k artigos — improvável para uso pessoal.

---

## Decisões técnicas e trade-offs

| Decisão | Pró | Contra | Quando revisitar |
|---------|-----|-------|------------------|
| SQLite | Sem infra, single-file, backup fácil | Concorrência de escrita limitada | Multi-usuário concorrente (improvável) |
| Thymeleaf | Objetivo de aprendizado, SSR puro | Menos reativo que React | Se HTMX travar (gatilho em DECISION-LOG) |
| HTMX | Sem build JS, server-driven | Limitado p/ UI muito complexa | Mesmo gatilho acima |
| Tailwind via CDN | Zero build, rápido p/ começar | Bundle maior, sem purge | Fase 7 (produção) — migrar p/ build |
| Monolito | Simples, deploy único | Escala horizontal limitada | Se crescer p/ multi-usuário |
| Jsoup + Playwright fallback | Cobre 90% rápido, resolve SPAs | Dois sistemas pra manter | Se Playwright cair muito, avaliar cabeamento direto |
| Services agnósticos | Prepara v2 SPA sem refactor | Indireção extra (mínima) | Nunca — é regra do projeto |
| Notes em markdown (Flexmark) | Uma entidade, poderosa | Render server-side (cachear) | Se performance for problema, cachear HTML renderizado |

---

## Configuração de ambiente

### Variáveis (`.env` / `application.yaml`)
```yaml
devorador:
  scrape:
    user-agent: "Devorador/1.0 (+https://seudominio.com)"
    timeout-ms: 10000
    min-word-count: 100              # abaixo disso, chama Playwright
    playwright-url: http://playwright-svc:3000/render
    playwright-enabled: true
  ia-tagging:
    enabled: false                   # ativar na Fase 4
    provider: openai                 # openai | anthropic | gemini
    api-key: ${IA_API_KEY}
    model: gpt-4o-mini
    max-tags: 5
  digest:
    enabled: true
    cron: "0 9 * * SUN"              # domingo 9h
    email-to: "voce@exemplo.com"
  backup:
    path: "/data/backups"
```

### Docker Compose (visão)
```yaml
services:
  app:
    build: .
    ports: ["8080:8080"]
    volumes:
      - sqlite-data:/data
      - ./backups:/data/backups
    environment:
      SPRING_DATASOURCE_URL: jdbc:sqlite:/data/dados.db
      DEVORADOR_SCRAPE_PLAYWRIGHT_URL: http://playwright-svc:3000/render
    depends_on: [playwright-svc]
    restart: unless-stopped

  playwright-svc:
    build: ./playwright-svc
    ports: ["3000:3000"]
    restart: unless-stopped

  caddy:
    image: caddy:2
    ports: ["80:80", "443:443"]
    volumes:
      - ./Caddyfile:/etc/caddy/Caddyfile
      - caddy-data:/data
    restart: unless-stopped

volumes:
  sqlite-data:
  caddy-data:
```
