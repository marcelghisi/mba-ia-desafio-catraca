# Implementation Plan: Painel e encontros finais

**Prerequisites:**
- Docker com Compose e Git no host; Node LTS no host só para escolher porta em worktree.
- Em container, a stack já em uso: Java 25, Spring Boot 4.2, Angular 22 e Postgres 18.
- Leitura da spec, do contrato, de `docs/decisions/technical-decisions-fundacao.md` e das regras em `.agents/rules/`.
- Nenhuma variável de ambiente, dependência ou migração nova.

Cada passo segue a regra de TDD do projeto: uma fatia por vez, com o teste falhando antes do código. Todo passo termina com os gates passando.

### Stage 1: Números no backend

**1. Contrato da API** - Escrever o contrato OpenAPI do painel e gerar os tipos do frontend.

**2. Definições no domínio** - Traduzir as definições da R12 em um objeto do domínio, sem dependência de framework, cobrindo todos os status de ingresso.

**3. Consulta do painel** - Criar o caso de uso e a consulta agrupada, com evento e ingressos lidos do mesmo instante, e expor a rota só ao dono do evento.

### Stage 2: Encontros entre as features

**4. Prova dos encontros** - Levar aos gates os encontros da spec com ações reais: venda nos dois canais, mudança de preço e de lotação, recusa, check-in, cancelamento e rajada. Um encontro que falhe é corrigido na regra que falhou, com registro no relatório.

### Stage 3: Tela e documentação

**5. Painel na página de gestão** - Entregar o painel como componente próprio, presente em todas as situações do evento, com o tratamento de falha da spec.

**6. Atualização e disposição final** - Buscar os números de novo depois de cada ação do organizador e organizar a página em duas colunas, sem perder o que foi digitado.

**7. README e guia dos agentes** - Registrar que o painel existe e onde ficam as definições dos números.
