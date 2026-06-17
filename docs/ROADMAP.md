# Devorador — Roadmap

> Roadmap incremental. Cada fase entrega valor usável sozinha. Foco em **reaprender a stack SSR** antes de adicionar complexidade.
>
> **Versão revisada (ronda 2):** escopo reduzido. Sem máquina de estados, sem fila/score, sem snapshots, sem highlights.

## Filosofia de entrega

- Pequenos incrementos usáveis
- Sem over-engineering nas fases iniciais
- Código manual + IA como copiloto (não auto-geração cega)
- **Disciplina:** camada de service agnóstica de UI desde o dia 1 (prepara v2 SPA)
- Cada fase = 1-2 semanas de codewell time

---

## Fase 0 — Fundação (semana 1)

**Objetivo:** Estruturar o projeto, validar a stack, ter algo rodando.

- [ ] Refatorar package para `br.dev.bielsolosos.devorador`
- [ ] Entidades base: `Article`, `Tag`, `ArticleTag`
- [ ] Migration inicial (Flyway ou schema.sql)
- [ ] Tela: listar artigos (cards layout, não tabela)
- [ ] Tela: adicionar artigo (form manual: URL + título + readDate)
- [ ] Service layer isolada (regra do projeto: controller não acessa repository)
- [ ] Dockerfile + docker-compose.yml (app + volume SQLite)
- [ ] README com instruções de run local

**Entrega:** App rodando local e no Docker, CRUD básico de artigos em cards.

---

## Fase 1 — Coleta de conteúdo (semana 2-3)

**Objetivo:** O usuário só cola a URL; o sistema faz o resto.

- [ ] Integrar **Jsoup** para fetch de HTML
- [ ] Extrair metadata: `<title>`, `<meta name="author">`, `<meta property="og:*>`, word count
- [ ] Calcular **tempo estimado de leitura** (word count / 200 WPM)
- [ ] Resolver redirects e canonical URL
- [ ] Dedup por URL canônica (normalizar: remover query params de tracking como `utm_*`, `ref`, `fbclid`)
- [ ] **Micro-serviço Playwright** (container Node separado, endpoint `POST /render?url=`)
- [ ] Fallback: se Jsoup retornar word count baixo → chama Playwright → repassa HTML pro Jsoup
- [ ] Graceful degradation: se ambos falharem, salva com `metadataFetchError`, permite título manual
- [ ] HTMX: adicionar artigo via fetch assíncrono, mostrar preview da metadata

**Entrega:** Colar URL → ver título/autor/tempo de leitura preenchidos automaticamente. SPAs também funcionam.

---

## Fase 2 — Tags + Categorias + busca simples (semana 4)

**Objetivo:** Organizar e encontrar artigos.

- [ ] Sistema de **tags** (many-to-many) com catálogo predefinido pelo usuário
- [ ] CRUD do catálogo de tags
- [ ] **Categorias hierárquicas** (ex: `backend/spring/security`) via path string
- [ ] Associar tag e categoria ao article (autocomplete no form)
- [ ] Filtros HTMX: por tag, categoria, domínio (sem reload)
- [ ] **Busca simples** por título (LIKE no SQLite)
- [ ] Layout em cards com tag chips e categoria badge

**Entrega:** Conseguir organizar e filtrar o acervo de leituras.

---

## Fase 3 — Notes em Markdown (semana 5)

**Objetivo:** Registrar o que aprendeu em cada artigo.

- [ ] Entidade `Note` (markdown, associada a Article)
- [ ] Adicionar/editar notes via HTMX (inline editing)
- [ ] Render markdown server-side com **Flexmark**
- [ ] Suporte a citações (`>`), código (```), listas, links, headings
- [ ] View de detalhe do article (metadata + review + notes consolidados)
- [ ] Avaliação: nota 1-5 + review em markdown

**Entrega:** Ler um artigo e registrar anotações ricas em markdown.

---

## Fase 4 — IA Tagging (semana 6-7)

**Objetivo:** Automatizar a categorização.

- [ ] Configurar LLM client (OpenAI/Anthropic/Gemini via Spring RestClient)
- [ ] Ao capturar conteúdo do artigo (Fase 1), enviar ao LLM
- [ ] Prompt: "Dado este conteúdo, sugira até N tags **desta lista**: {catalogo}"
- [ ] LLM só sugere tags do catálogo existente (não inventa)
- [ ] Sugestões pré-marcardas no form, usuário confirma/edita
- [ ] Conteúdo enviado ao LLM é efêmero (não persistir)
- [ ] Toggle de ativar/desativar IA (env var)
- [ ] Re-tag manual: endpoint para re-sugerir tags de um article existente

**Entrega:** Colar URL → ver tags sugeridas automaticamente, só confirmar.

---

## Fase 5 — Estatísticas (semana 8)

**Objetivo:** Metrificar o consumo de conteúdo.

- [ ] Dashboard: artigos/mês, tempo total de leitura, taxa com nota
- [ ] Top domains, top tags, top categorias
- [ ] Heatmap de leitura (estilo GitHub contributions) — renderização server-side SVG
- [ ] Filtros de período no dashboard (HTMX)

**Entrega:** Ver quanto e o que está lendo, visualmente.

---

## Fase 6 — Digest + Integrações (semana 9-10)

**Objetivo:** Conectar com o ecossistema pessoal.

- [ ] Digest semanal: agregação por email ou webhook (cron domingo 9h)
- [ ] Regra de silêncio: zero artigos na semana → não envia
- [ ] Webhook outbound: notificar Fatia-Rápida em eventos (`article.added`, `digest.weekly`)
- [ ] API de importação: bulk import de bookmarks (HTML do navegador, Pocket export CSV)
- [ ] Bookmarklet mínimo: salvar artigo com 1 clique a partir do navegador
- [ ] Integração com Biel-quest: ganhar XP por artigo registrado (via webhook)

**Entrega:** Devorador como parte do fluxo pessoal automatizado.

---

## Fase 7 — Deploy VPS + Auth + Polish (semana 11)

**Objetivo:** Produção de verdade.

- [ ] Deploy na VPS via Docker Compose (app + Playwright + Caddy)
- [ ] Caddy reverse proxy com TLS automático
- [ ] Backup automático do SQLite (cron + backup local/S3)
- [ ] Healthcheck endpoint (Actuator)
- [ ] Autenticação básica (Spring Security, login + senha, sessão)
- [ ] Logging estruturado
- [ ] Migrar Tailwind de CDN para build (purge, bundle menor)
- [ ] Páginas de erro customizadas (4xx, 5xx)

**Entrega:** Serviço público acessível e resiliente.

---

## Fase 8 — Busca avançada (FTS5) (semana 12)

**Objetivo:** Encontrar artigos por conteúdo, não só por título.

- [ ] Configurar SQLite FTS5 (virtual table espelhando Article + Notes + Review)
- [ ] Triggers para manter FTS atualizado (insert/update/delete)
- [ ] Busca com ranking BM25
- [ ] Operadores: `AND`, `OR`, `NOT`, `*`, `"frase exata"`
- [ ] Snippet com destaque do termo (`snippet()`)
- [ ] Filtros combinados (tag + categoria + período + texto + domínio + nota)

**Entrega:** Buscar "spring security" e achar todos os artigos + notes relacionadas.

---

## Fase v2 — SPA (após deploy VPS estável)

**Objetivo:** Reforçar o padrão de mercado (Spring API + React) no mesmo domínio.

- [ ] Adicionar `springdoc-openapi` → spec OpenAPI automática
- [ ] Criar `@RestController` reutilizando os mesmos Services (sem duplicar lógica)
- [ ] Frontend React/Next consumindo a API REST
- [ ] Gerar types + API client a partir do spec (com IA acelerando o boilerplate)
- [ ] Thymeleaf pode continuar em paralelo ou ser desativado
- [ ] Mesmo banco, mesmo domínio, mesma lógica de negócio

> **Gatilho antecipado:** se uma interação específica ficar complexa demais em HTMX durante as fases SSR, **migrar naquele ponto** — não esperar a v2. A disciplina "services agnósticos" torna a saída barata. Ver observação em `DECISION-LOG.md`.

**Entrega:** Peça de portfólio dupla — mesma app em SSR e SPA.

---

## Fase AWS — Migração para nuvem (futuro, estudo)

**Objetivo:** Aprender AWS evoluindo o Devorador.

Migração progressiva, componente por componente:

- [ ] **Estágio 1:** SQLite → RDS PostgreSQL; app no ECS Fargate ou App Runner
- [ ] **Estágio 2:** Backups do DB → S3
- [ ] **Estágio 3:** Playwright → Lambda (container image) + SQS p/ scrape assíncrono
- [ ] **Estágio 4:** IA tagging via Bedrock ou Lambda + API externa
- [ ] **Estágio 5:** `@Scheduled` → EventBridge Scheduler + Lambda
- [ ] **Estágio 6:** FTS5 → OpenSearch (só se base crescer muito)
- [ ] **Estágio 7:** Spring Security session → Cognito

> **Recomendação:** parar no Estágio 3 (~$21/mês). Ver detalhes em `COSTS.md`.

---

## Métricas de sucesso

| Métrica | Meta |
|---------|------|
| Tempo do "colar URL" ao "artigo salvo com metadata" | < 3s |
| Artigos registrados/mês (uso real) | > 10 |
| Taxa de artigos que viram note | > 50% |
| Uptime na VPS | > 99% |

---

## Resumo de fases

| Fase | Foco | Esforço est. |
|------|------|--------------|
| 0 | Fundação + cards | 4-6h |
| 1 | Coleta (Jsoup + Playwright) | 10-12h |
| 2 | Tags + categorias + busca simples | 6-8h |
| 3 | Notes markdown + avaliação | 6-8h |
| 4 | IA tagging | 8-10h |
| 5 | Estatísticas + heatmap | 8-10h |
| 6 | Digest + webhooks + import | 8-10h |
| 7 | Deploy VPS + auth + polish | 6-8h |
| 8 | Busca FTS5 | 6-8h |
| **Total Fases 0-8** | | **~60-75h** |
| v2 SPA | REST + React | 15-20h |
| AWS | Migração incremental | 20h+ |

---

## Cortes confirmados (não reintroduzir)

- ❌ Máquina de estados de article (BACKLOG/READING/READ/ARCHIVED)
- ❌ Score automático e fila inteligente de leitura
- ❌ Stale detection (artigo expirado no backlog)
- ❌ Snapshots / anti-link-rot / checagem de links quebrados
- ❌ Highlights como entidade separada
- ❌ Prioridade manual de leitura
