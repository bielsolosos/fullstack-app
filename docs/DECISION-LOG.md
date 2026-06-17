# Devorador — Decision Log

> Memória das conversas que originaram o projeto. Use este doc como contexto inicial em futuras sessões de IA.

## Contexto do autor

- **Perfil:** Desenvolvedor back-end, forte em Spring Boot, experiência em Angular/React no front (acostumado a fazer endpoints Spring + telas SPA)
- **Objetivo de aprendizado:** Reaprender Thymeleaf, HTMX e Tailwind em projeto full SSR (stack que não domina, diferentemente de SPA que já faz no trabalho)
- **Infra atual:** VPS própria com Docker; interesse futuro em AWS (estudo)
- **Stack preferida:** Spring Boot + Thymeleaf + HTMX + Tailwind + SQLite
- **Projetos pessoais em produção hoje:**
  - **Noto** — clone do Notion / gerenciador de notas
  - **Fatia-Rápida** — cronjob e executor de scripts no Raspberry Pi (envia notificações por email/Telegram)
  - **Biel-quest** — gamificação do dia a dia com tarefas diárias
- **Filosofia de desenvolvimento:** Desenvolvimento orientado a IA, codando os projetos manualmente fora disso

## Como chegamos à ideia

### Sessão de brainstorming (ronda 1)
Partimos de 12 ideias iniciais divididas em 3 categorias (utilitários, projetos de estudo com regras pesadas, wild cards). O autor descartou:

- **Pingote** e **Bilhete** — já resolvidos (softcore) via Fatia-Rápida (notificações por email/Telegram)
- **Marca-página** e **Catálogo** — interessantes mas isolados

A virada de chave foi **combinar Marca-página + Catálogo** num único produto focado em **artigos técnicos** (o autor lê muito Medium técnico e quer metrificar/categorizar isso). Daí nasceu o **Devorador**.

### Ronda de refinamento (ronda 2)
O autor revisou a proposta e fez cortes/importantes que **redefiniram o escopo**:

1. **Ciclo de vida simplificado:** o Devorador é um **diário/banco de conhecimento do que já foi lido**, não uma fila de leitura. Só entram artigos já consumidos. → cortada a máquina de estados (BACKLOG/READING/READ/ARCHIVED).
2. **Highlights descartados:** Notes em markdown (com citações via `>`) resolvem o caso de uso com uma entidade só.
3. **Fila inteligente / score automático descartados:** não há backlog a priorizar.
4. **Snapshots / anti-link-rot descartados:** o conteúdo capturado é efêmero — serve só pra IA sugerir tags, depois pode descartar.
5. **Jsoup sozinho não basta:** sites SPA (React/Vue client-side) devolvem shell vazio. Solução: **Jsoup primeiro, fallback para micro-serviço Playwright**.
6. **Tags predefinidas + IA:** o usuário mantém um catálogo; ao colar a URL, captura o conteúdo e um LLM sugere tags **do catálogo existente** (não inventa novas). Busca inicial por título + tag.
7. **Arquitetura em camadas com services agnósticos de UI:** desde o dia 1, a camada de service não sabe se é chamada por `@Controller` (Thymeleaf) ou `@RestController`. Isso prepara uma **v2 SPA** reutilizando 100% dos services.

## Decisões-chave registradas

| # | Decisão | Justificativa |
|---|---------|---------------|
| 1 | **Nome:** Devorador | — |
| 2 | **Stack:** Spring Boot 3.5 + Java 21 + Thymeleaf + HTMX 2 + Tailwind (CDN inicialmente) + SQLite + Jsoup | Aproveita projeto existente; cumpre objetivo de aprendizado |
| 3 | **Arquitetura inicial:** Monolito SSR, sem SPA, sem API REST separada (HTMX nos pontos de interatividade) | Reaprender Thymeleaf/HTMX — stack que o autor não domina (SPA ele já faz no trabalho) |
| 4 | **Services agnósticos de UI:** prepara v2 REST sem refactor | Permite fazer os dois mundos em sequência sobre o mesmo domínio |
| 5 | **Scrape híbrido:** Jsoup (default) + micro-serviço Playwright (fallback p/ SPA) | Jsoup cobre ~90% dos blogs técnicos (SSR por SEO); Playwright resolve o resto |
| 6 | **Escopo do artigo:** só o que já foi lido (`readDate` obrigatório, `archived` opcional) | Sem fila de leitura — isso é outro produto |
| 7 | **Notes em markdown** (uma entidade, sem Highlights separados) | Markdown com citações cobre o caso de uso |
| 8 | **IA tagging a partir de catálogo predefinido** | Controle do usuário; LLM só sugere, não inventa |
| 9 | **Deployment:** Docker na VPS; SQLite como volume montado | Sem custo adicional |
| 10 | **Caminho v2 SPA:** após deploy VPS, expor REST + frontend React/Next consumindo | Reforça o padrão de mercado (Spring API + React) no mesmo domínio |
| 11 | **Caminho AWS:** migração incremental após v2 | Estudo de AWS evoluindo o produto |

## Escopo cortado explicitamente

Para evitar re-introdução por engano em futuras sessões:

- ❌ Máquina de estados de artigo (BACKLOG/READING/READ/ARCHIVED com transições)
- ❌ Score automático e fila inteligente de leitura
- ❌ Stale detection (artigo expirado no backlog)
- ❌ Snapshots / anti-link-rot / checagem de links quebrados
- ❌ Highlights como entidade separada
- ❌ Prioridade manual de leitura

## Observação sobre SPA (checkpoint de saída de emergência)

> **Trigger de migração antecipada:** se, durante as fases SSR, uma interação específica ficar **genuinamente complexa em HTMX** (ex: drag-and-drop rico, estado de UI complicado, real-time), **não force**. Migrar para SPA é trivial quando:
> - A camada de service já é agnóstica (regra deste projeto desde o dia 1).
> - Usa-se IA para gerar a camada REST a partir dos services (OpenAPI/Springdoc gera o spec, e o frontend consome).
>
> **Ou seja:** a disciplina "services agnósticos" é o seguro. Se o HTMX travar, a saída pra SPA é rápida e barata. Use este critério pragmático, não ideológico.

## Próximos passos acordados

- Detalhar roadmap → ver `ROADMAP.md`
- Detalhar regras de negócio → ver `BUSINESS-RULES.md`
- Detalhar stack e arquitetura → ver `ARCHITECTURE.md`
- Estimar custos → ver `COSTS.md`

## Referências da sessão

- Skill de brainstorming usada: `johnlindquist/claude@brainstorm` (instalada globalmente)
- Técnicas aplicadas: geração de quantidade, combinação de ideias, SCAMPER mental, reverse brainstorming implícito nos cortes do autor
