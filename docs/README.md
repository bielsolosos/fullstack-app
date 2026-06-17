# Devorador — Documentação do Projeto

> **Devorador** é um diário/banco de conhecimento de artigos técnicos já lidos, com coleta automática de metadata (Jsoup + Playwright), tags sugeridas por IA a partir de catálogo predefinido, notas em markdown e estatísticas. Stack: Spring Boot + Thymeleaf + HTMX + Tailwind + SQLite.

## Como usar esta documentação

Em futuras sessões de IA, comece lendo os docs nesta ordem para recuperar contexto:

1. **[DECISION-LOG.md](./DECISION-LOG.md)** — Por que este projeto existe, contexto do autor, decisões-chave, escopo cortado
2. **[ARCHITECTURE.md](./ARCHITECTURE.md)** — Stack técnica, modelo de dados, padrões, services agnósticos, Jsoup+Playwright, caminho AWS
3. **[BUSINESS-RULES.md](./BUSINESS-RULES.md)** — Regras de negócio detalhadas (referência ao implementar)
4. **[ROADMAP.md](./ROADMAP.md)** — Fases incrementais (0-8) + v2 SPA + AWS
5. **[COSTS.md](./COSTS.md)** — Estimativa de recursos e custos (VPS vs AWS)

## Resumo executivo

- **O quê:** Sistema para registrar, organizar e metrificar artigos técnicos já lidos
- **Por quê:** Reaprender Thymeleaf + HTMX + Tailwind em SSR; organizar o acervo de leituras técnicas
- **Stack:** Spring Boot 3.5 / Java 21 / Thymeleaf / HTMX 2 / Tailwind / SQLite / Jsoup + Playwright (fallback) / Flexmark (markdown) / LLM (IA tagging)
- **Arquitetura:** Monolito SSR com camada de service agnóstica de UI (prepara v2 SPA sem refactor)
- **Deploy:** Docker na VPS; futuro AWS (ECS + RDS + S3 + Lambda)
- **Autor:** Dev back-end (Spring Boot), acostumado a Spring + Angular/React no trabalho
- **Fase atual:** Planejamento concluído, pronto para Fase 0 (fundação)

## Escopo (o que NÃO é)

Para evitar desvios em futuras sessões:

- **Não é** uma fila de leitura / "ler depois" — só entram artigos já lidos
- **Não tem** máquina de estados, score, prioridade, stale detection
- **Não tem** snapshots / anti-link-rot / checagem de links
- **Não tem** highlights como entidade separada (Notes em markdown cobrem)
- **Não é** multi-usuário (single-user até migração Cognito na AWS)

## Estado atual do repo

O repo (`fullstack-app`) ainda contém o app de exemplo original (landing page + gerenciador de itens simples). A refatoração para `Devorador` acontecerá na **Fase 0** do roadmap.

- `src/main/resources/templates/index.html` — Landing page (Material Design 3) — será substituída
- `src/main/resources/templates/itens.html` — Gerenciador de itens (será removido/substituído)
- `src/main/java/.../controllers/HomeController.java` — Controller de exemplo (será refatorado)
- `docs/` — Esta documentação

## Observação sobre SPA (checkpoint de saída)

> A arquitetura é SSR-first (Thymeleaf + HTMX) por escolha de aprendizado. **Se uma interação específica ficar complexa demais em HTMX durante o desenvolvimento, não force** — migre para SPA naquele ponto. A disciplina "services agnósticos de UI" torna a saída barata:
>
> 1. `springdoc-openapi` gera o spec REST a partir dos controllers
> 2. IA gera types + API client + components boilerplate a partir do spec
> 3. Frontend React/Next consome a API reutilizando 100% da lógica de negócio
>
> Use este critério pragmático, não ideológico. Ver detalhe em `DECISION-LOG.md`.

## Próxima ação

Iniciar **Fase 0 — Fundação** (ver `ROADMAP.md`):
- Refatorar package para `br.dev.bielsolosos.devorador`
- Criar entidades `Article`, `Tag`, `ArticleTag`
- Configurar migrations (Flyway)
- Layout em cards
- Service layer isolada (agnóstica de UI)
- Dockerfile + docker-compose
