# Devorador — Regras de Negócio

> Especificação das regras que governam o comportamento do sistema. Use como referência ao implementar services e testes.
>
> **Versão revisada (ronda 2):** escopo reduzido — sem máquina de estados, sem fila/score, sem snapshots, sem highlights. O Devorador é um **diário/banco de conhecimento do que já foi lido**.

## 1. Entidade central: Article

Um Article representa um artigo técnico (ou conteúdo) que o usuário **já leu** e quer registrar.

### 1.1 Coleta de metadata (ao salvar URL)

**Trigger:** Usuário cola uma URL + informa `readDate`.

**Regras:**
1. Normalizar a URL ANTES de qualquer outra ação:
   - Seguir redirects HTTP (até 5 hops)
   - Resolver `<link rel="canonical">` se presente
   - Remover query params de tracking: `utm_*`, `fbclid`, `gclid`, `ref`, `mc_cid`, `mc_eid`, `_ga`
   - Forçar scheme HTTPS quando disponível
   - Lowercase o domínio
   - Remover fragment (`#section`)
2. A URL resultante é a **URL canônica** — usada para dedup
3. Se a URL canônica já existe no banco:
   - **Não criar novo Article**
   - Retornar o Article existente (permitir adicionar nota/tag a ele)
   - Notificar usuário (flash message: "Você já registrou este artigo em {readDate}")
4. Capturar conteúdo (fluxo Jsoup → Playwright fallback, ver `ARCHITECTURE.md`):
   - Extrair título: `og:title` > `twitter:title` > `<title>` > primeiro `<h1>`
   - Extrair autor: `article:author` > `author` meta > schema.org JSON-LD `author.name`
   - Contar palavras do conteúdo principal (maior `<article>`/`<main>`/`<body>`, removendo script/style/nav/footer/aside)
   - Calcular tempo de leitura: `ceil(wordCount / 200)` minutos (mínimo 1)
5. Se a captura falhar (timeout, 4xx, 5xx, SPA sem Playwright):
   - Salvar Article com `metadataFetchError = true`
   - Permitir edição manual do título
   - Word count e tempo de leitura ficam nulos

### 1.2 Estado do Article (simplificado)

**Não há máquina de estados.** Um Article tem apenas:

| Campo | Tipo | Regra |
|-------|------|-------|
| `readDate` | Date (obrigatório) | Quando o usuário leu. Informado no cadastro. |
| `archived` | bool (default false) | Só pra "tirar da vista" — não aparece na listagem padrão. Filtro, não estado. |

**Operações:**
- **Arquivar:** seta `archived = true`. Sem restrição.
- **Desarquivar:** seta `archived = false`. Sem restrição.
- **Editar:** título, autor, nota, review, tags, categoria, readDate — tudo editável a qualquer momento.
- **Deletar:** remove Article e suas Notes (cascade). Sem trash bin.

> Não existe "começar a ler", "terminar de ler", "reabrir". Se o artigo está no Devorador, é porque já foi lido.

### 1.3 Avaliação e review

- `nota`: 1-5 (estrelas), nullable
- `review`: texto em **markdown**, 0-5000 caracteres, nullable
- Ambos opcionais — pode registrar um artigo só com URL + readDate
- Editáveis a qualquer momento

---

## 2. Tags

### 2.1 Catálogo predefinido
- O usuário mantém um **catálogo de tags** que cadastra previamente (ex: `spring`, `sql`, `aws`, `arquitetura`, `carreira`, `devops`)
- Ao taggear um artigo, escolhe **do catálogo** (autocomplete no form)
- Tags não são inventadas livremente no fluxo de cadastro — só via gestão explícita do catálogo

### 2.2 Regras gerais
- Tag é case-insensitive (sempre salva em lowercase)
- Não pode haver tags duplicadas
- Nome: 2-30 caracteres, `[a-z0-9-_/]`
- Article pode ter 0 a N tags
- Deletar tag do catálogo: oferece dissociar de todos os articles (remove a associação, não deleta o article)

### 2.3 IA Tagging (Fase 4)

**Trigger:** Após capturar o conteúdo do artigo (Jsoup/Playwright), antes do usuário salvar.

**Regras:**
1. Enviar para o LLM: o conteúdo do artigo + a lista de tags do catálogo existente
2. Prompt: "Dado este conteúdo, sugira até {maxTags} tags **desta lista**: {catalogo}. Responda só com os nomes das tags, separados por vírgula."
3. O LLM **só pode sugerir tags que existem no catálogo** — não inventa novas
4. As sugestões aparecem pré-marcardas no form, mas o usuário **confirma/edita** antes de salvar
5. Se o LLM não sugerir nada (ou se IA estiver desativada) → form vem sem tags pré-selecionadas
6. O conteúdo enviado ao LLM **não é persistido** — é efêmero, só pra sugestão

### 2.4 Tags vs Categorias
- **Tag:** livre (do catálogo), não hierárquica, multi-por-article
- **Categoria:** hierárquica, única por article (ou nenhuma)

---

## 3. Categorias (hierárquicas)

### 3.1 Estrutura
- Armazenada como `path` string: `backend/spring/security`
- Cada nó é uma categoria; `/` separa níveis
- Profundidade máxima: 5 níveis
- Nomes de nó: 2-30 chars, `[a-z0-9-]`

### 3.2 Regras
- Não pode criar categoria duplicada no mesmo nível
- Ao deletar categoria pai, filhos podem ser:
  - Movidos para avô (default)
  - Ou deletados em cascata (com confirmação)
- Article fica sem categoria se a sua for deletada em cascata
- Filtro por categoria inclui subcategorias (filtrar por `backend` pega tudo sob `backend/*`)

---

## 4. Notes (notas em markdown)

- Texto livre em **markdown** associado a um Article
- 1 article → N notes
- `conteudo`: 1-10000 caracteres
- Render no server-side com **Flexmark** (cachear HTML renderizado se performance for problema)
- Suporta citações (`>`), código (```), listas, links, headings — o que markdown permite
- Editar uma note atualiza `updatedAt`
- Deletar article → cascade deleta suas notes

> **Highlights foram cortados.** Caso queira citar um trecho do artigo, use `> trecho` dentro da note em markdown.

---

## 5. Digest semanal

**Trigger:** Cron domingo 9h (`0 9 * * SUN`).

**Conteúdo do digest:**
1. Resumo: "Você registrou X artigos esta semana (Y minutos de leitura)"
2. Lista de artigos adicionados na semana (título, domínio, nota dada)
3. Top 3 tags da semana
4. Top 3 domínios da semana

**Entrega:**
- Email (Spring Boot Mail) — se `email-to` configurado
- Webhook outbound (HTTP POST) — para integração com Fatia-Rápida / Telegram

**Regra de silêncio:** Se zero artigos registrados na semana → não envia digest (evita spam)

---

## 6. Busca

### 6.1 Busca inicial (Fase 2)
- `LIKE '%termo%'` em título (case-insensitive)
- Filtro por tag (uma ou várias)
- Filtro por categoria (inclui subcategorias)
- Filtro por domínio
- Filtro por `archived` (default: não mostrar arquivados)

### 6.2 Busca full-text (Fase 8, FTS5)
- Indexa: título, notes (conteúdo markdown sem sintaxe), review
- Query com ranking BM25
- Suporta operadores: `AND`, `OR`, `NOT`, `*` (prefixo), `"frase exata"`
- Resultado ordenado por relevância
- Snippet com destaque do termo (`snippet()` do FTS5)

### 6.3 Filtros combináveis
| Filtro | Origem | Tipo |
|--------|--------|------|
| Tag | Article.tags | multi-seleção |
| Categoria | Article.categoria | multi-seleção (inclui filhos) |
| Período | Article.readDate | intervalo de datas |
| Texto | FTS5 ou LIKE | string |
| Domínio | Article.dominio | multi-seleção |
| Nota mínima | Article.nota | >= valor |
| Arquivados | Article.archived | bool |

Regra: filtros são AND entre si; dentro de um filtro multi-seleção é OR.

---

## 7. Importação bulk

### 7.1 Import de bookmarks HTML (formato Netscape)
- Parser do arquivo `bookmarks.html` exportado do navegador
- Criar Article para cada `<A HREF="...">`
- Aplicar coleta de metadata assíncrona (não bloquear import)
- Tags: usar pastas `<DT><H3>` como categorias
- Dedup: URLs já existentes são puladas (com log)

### 7.2 Import de Pocket export (CSV)
- Colunas: `url`, `title`, `tags`, `time_added`
- Mapear tags do Pocket → tags do Devorador (do catálogo; ignora as que não existem)

### 7.3 Regras de importação
- Job em background (não bloquear UI)
- Mostrar progresso via HTMX polling
- Limite: 10.000 URLs por import
- Rate limit de scrape: 1 a cada 2 segundos
- `readDate` dos imports: usar `time_added` do Pocket, ou data do import para bookmarks

---

## 8. Autenticação (Fase 7)

- Single-user inicial: 1 login + senha (Spring Security, sessão)
- Senha hasheada com BCrypt
- Sem registro self-service (configurado via env var no deploy)
- Futuro (Cognito na AWS): multi-usuário com dados isolados por `userId`

---

## 9. Webhooks outbound (integrações)

### 9.1 Eventos disparados
| Evento | Quando | Payload |
|--------|--------|---------|
| `article.added` | Novo article criado | `{articleId, titulo, url, dominio, readDate}` |
| `digest.weekly` | Digest gerado | `{totalRegistrados, totalMinutos, artigos: [...]}` |

### 9.2 Regras de entrega
- POST HTTP com JSON no body
- Header `X-Devorador-Event: <event>` e `X-Devorador-Signature: <HMAC-SHA256>`
- Timeout: 5s
- Retry: 3 tentativas com backoff exponencial (10s, 30s, 90s)
- Falha persistente → logar em `WebhookDeliveryLog` (inspeção manual)

---

## 10. Regras de validação (resumo)

| Campo | Regra |
|-------|-------|
| Article.url | URL válida (http/https), normalizada |
| Article.titulo | 1-300 caracteres (preenchido por scrape ou manual) |
| Article.readDate | Obrigatório, não pode ser futura |
| Article.nota | 1-5 ou null |
| Article.review | 0-5000 caracteres, markdown |
| Tag.nome | 2-30 chars, `[a-z0-9-_/]`, lowercase |
| Categoria.path | 2-30 chars por nó, max 5 níveis |
| Note.conteudo | 1-10000 caracteres, markdown |

---

## 11. Casos de borda documentados

1. **URL redireciona para paywall/login** → scrape ainda tenta; se conteúdo for vazio, `wordCount = null`, `tempoLeituraMinutos = null`, marca `metadataFetchError`
2. **Artigo é PDF** → não fazer scrape de HTML; tentar extrair texto com PDFBox no futuro; por ora salvar só com título da URL
3. **Domínio bloqueia bots (403)** → respeitar, marcar erro, permitir título manual
4. **Usuário tenta salvar URL inválida** → validar formato antes de normalizar; erro 400
5. **Article sem nota** → válido; nota é opcional
6. **SPA sem Playwright disponível** → salva com `metadataFetchError`, permite edição manual; quando Playwright voltar, pode re-executar scrape do article
7. **Dedup após mudança de canonical** → se o site mudou a canonical e agora bate com outro article, manter ambos (não merge automático); apenas logar aviso
8. **Re-scrape** → endpoint manual `POST /articles/{id}/rescrape` re-executa a coleta; útil quando o Playwright estava fora
