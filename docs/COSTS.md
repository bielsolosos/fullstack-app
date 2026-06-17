# Devorador — Estimativa de Recursos e Custos

> Estimativas baseadas em uso pessoal/individual. Valores em USD (1 USD ≈ R$ 5,50 em jun/2026). Revisar conforme adoção real.
>
> **Versão revisada (ronda 2):** escopo reduzido (sem snapshots, sem checagem de links) → menos disco e menos processamento.

## Premissas de uso

| Métrica | Estimativa inicial | Pico projetado (1 ano) |
|---------|--------------------|------------------------|
| Artigos registrados (total) | 500 | 5.000 |
| Artigos adicionados/mês | 50 | 150 |
| Notes por artigo | 1-3 | 3-5 |
| Usuários | 1 (você) | 1-3 |
| Requisições/dia | ~100 | ~500 |
| Scrape de metadata/dia | ~5 | ~20 |
| Invocações de LLM/dia (IA tagging) | ~5 | ~20 |

---

## Cenário 1 — VPS existente (fase atual e próxima)

Você já tem a VPS. O Devorador roda como container adicional (app + Playwright).

### Recursos consumidos
| Recurso | Consumo estimado | Observação |
|---------|------------------|------------|
| RAM (app Spring) | 150-300 MB | Otimizar com `-Xmx256m` |
| RAM (Playwright container) | 200-400 MB | Chromium headless; picos em render |
| CPU | < 1% idle, picos em scrape/LLM | Breves |
| Disco (banco) | < 30 MB | SQLite com 5k artigos (sem snapshots, fica pequeno) |
| Disco (backups) | < 50 MB | Rotação de 7 dias |
| Rede | < 1 GB/mês | Scrapes + tráfego web + chamadas LLM |

### Custo adicional mensal
| Item | Custo |
|------|-------|
| VPS (já existente) | **$0 adicional** |
| Domínio (já existente) | **$0 adicional** |
| Email para digest | $0 (SMTP grátis tipo Gmail/Brevo free tier) |
| LLM (IA tagging) | ~$0.10-0.50 (modelos mini, ~20 calls/dia) |
| **Total** | **~$0.50/mês** |

> Sem snapshots, o disco fica mínimo. O único custo novo é o LLM, e é frações de centavo por chamada com modelos `gpt-4o-mini` equivalentes.

### Atenções de capacidade
- **RAM é o gargalo.** Spring + Playwright juntos pedem ~500-700 MB. Se a VPS tiver 1 GB, cabe apertado com outros containers. Opções:
  - GraalVM native image para o Spring → RAM cai p/ ~50-80 MB (mas compilação lenta + config reflection)
  - Playwright sob demanda (iniciar container só no fallback, parar depois) — economiza RAM ocioso
- **SQLite:** escrita serializada — irrelevante para 1 usuário
- **Custo de LLM pode crescer:** se importar 10k bookmarks com IA tagging, são 10k chamadas. Avaliar batch ou desativar IA no import.

---

## Cenário 2 — Migração para AWS (Estágios 1-3)

### Estágio 1: Lift & shift (ECS Fargate + RDS Postgres)

| Serviço | Configuração | Custo/mês | Observação |
|---------|--------------|-----------|------------|
| ECS Fargate (app) | 0.25 vCPU + 0.5 GB RAM | ~$7 | Spring container |
| ECS Fargate (Playwright) | 0.5 vCPU + 1 GB RAM | ~$14 | Ou Lambda (Estágio 3) |
| RDS PostgreSQL | db.t4g.micro, 20 GB | ~$13 | Pode usar Aurora Serverless v2 (~$15) |
| Route 53 (domínio) | 1 hosted zone | $0.50 | Se já tiver domínio |
| **Subtotal** | | **~$35** | (Playwright como container) |

> Se pular direto pro Estágio 3 (Playwright em Lambda), o subtotal cai para **~$21** (sem container Playwright dedicado).

### Estágio 2: + S3 para backups

| Serviço | Configuração | Custo/mês |
|---------|--------------|-----------|
| S3 Standard | < 1 GB (backups SQLite) | $0.023 |
| **Subtotal adicional** | | **~$0.03** |

### Estágio 3: + SQS + Lambda para scrape assíncrono (Playwright)

| Serviço | Configuração | Custo/mês |
|---------|--------------|-----------|
| SQS | ~150 msgs/mês | $0 (free tier cobre 1M) |
| Lambda (Playwright container) | 150 invocações, ~10s cada, 1GB | ~$0.50 (free tier cobre a maior parte) |
| **Subtotal adicional** | | **~$0.50** |

### Custo de LLM (IA tagging) — qualquer cenário
| Provider | Modelo | Custo por 1k calls | Custo/mês (20/dia) |
|----------|--------|--------------------|--------------------|
| OpenAI | gpt-4o-mini | ~$0.15 | ~$0.10 |
| Anthropic | claude-3-5-haiku | ~$0.25 | ~$0.15 |
| Google | gemini-1.5-flash | ~$0.10 | ~$0.06 |
| AWS Bedrock | (varia) | similar | similar |

### Total AWS (Estágios 1-3 + LLM): **~$22-36/mês**

---

## Cenário 3 — AWS completo (Estágios 1-7)

Acrescentando OpenSearch, EventBridge e Cognito:

| Serviço | Custo/mês | Observação |
|---------|-----------|------------|
| Estágios 1-3 + LLM | $22-36 | (acima) |
| OpenSearch Serverless | ~$45-60 | **O item mais caro.** Só vale se base crescer muito; FTS5 do Postgres pode substituir até lá. |
| EventBridge Scheduler | ~$1 | 2 schedules (digest, backup) |
| Cognito | $0 | Free tier: 50k MAU |
| CloudWatch Logs | ~$1 | 1 GB de ingest |
| Secrets Manager | $0.40 | 1 secret (DB password) |
| **Total completo** | **~$70-100/mês** | |

> **Recomendação:** Pare no Estágio 3 (~$22-36/mês). OpenSearch só se FTS5/Postgres não der conta. O custo salta para $70+ quase só por causa do OpenSearch.

---

## Comparativo consolidado

| Cenário | Custo/mês | Custo/ano | Quando |
|---------|-----------|-----------|--------|
| VPS existente (SQLite + Playwright) | ~$0.50 | ~$6 | Hoje → Fase 7 |
| AWS Estágios 1-3 (sem OpenSearch) | ~$22-36 | ~$260-430 | Fase AWS inicial |
| AWS completo (com OpenSearch) | ~$70-100 | ~$840-1200 | Só se base explodir |

---

## Recursos de desenvolvimento (não financeiros)

### Tempo estimado por fase (codewell time, sem IA gerando tudo)
| Fase | Esforço | Notas |
|------|---------|-------|
| Fase 0 (fundação + cards) | 4-6h | Refatorar + Docker |
| Fase 1 (coleta Jsoup+Playwright) | 10-12h | Micro-serviço é o trabalho |
| Fase 2 (tags + categorias + busca) | 6-8h | HTMX nos filtros |
| Fase 3 (notes markdown + avaliação) | 6-8h | CRUD + Flexmark |
| Fase 4 (IA tagging) | 8-10h | LLM client + prompt eng. |
| Fase 5 (estatísticas + heatmap) | 8-10h | Agregações SQL + SVG |
| Fase 6 (digest + integrações) | 8-10h | Webhooks + import |
| Fase 7 (deploy VPS + auth) | 6-8h | Caddy + auth + backup |
| Fase 8 (busca FTS5) | 6-8h | Configuração FTS5 + triggers |
| **Total Fases 0-8** | **~60-75h** | ~3 meses em ritmo sustentável |
| v2 SPA | 15-20h | REST + React |
| AWS | 20h+ | Migração incremental |

### Dependências externas (contas/serviços)
| Recurso | Para quê | Custo |
|---------|----------|-------|
| SMTP (Brevo/Gmail) | Digest por email | Free tier |
| LLM API key | IA tagging | ~$0.10-0.50/mês |
| Domínio | URL pública | Já tem |
| VPS | Hospedagem | Já tem |
| Conta AWS | Estágio AWS | Free tier p/ começar |

---

## Riscos de custo e mitigações

| Risco | Probabilidade | Mitigação |
|-------|---------------|-----------|
| LLM estourar no import bulk | Média | Desativar IA tagging no import; ou batch em 1 chamada p/ múltiplas URLs |
| OpenSearch ficar caro | Alta se adotar cedo | Manter FTS5/Postgres até 100k+ artigos |
| Playwright container comer RAM | Média na VPS | Iniciar sob demanda; migrar p/ Lambda na AWS |
| RDS escalar sozinho | Média | Usar `db.t4g.micro` com auto-stop (Aurora Serverless) |
| S3 crescer sem limite | Baixa (sem snapshots) | Backups têm rotação de 7 dias |

---

## Checklist de economia antes de migrar para AWS

Antes de sair da VPS, validar:
- [ ] Uso real confirma que SQLite é gargalo (provavelmente não é)
- [ ] VPS não aguenta mais containers (RAM > 80%)
- [ ] Precisa de multi-usuário (Cognito)
- [ ] Quer aprender AWS especificamente (motivo legítimo por si só)

Se nenhuma das caixas estiver marcada, **ficar na VPS é a escolha correta** do ponto de vista de custo-benefício.
