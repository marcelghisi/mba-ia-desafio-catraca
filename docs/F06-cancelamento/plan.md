# Implementation Plan: Cancelamento

**Prerequisites:**
- Docker com Compose e Git no host; Node LTS no host só para escolher porta em worktree.
- Em container, a stack já em uso: Java 25, Spring Boot 4.2, Angular 22 e Postgres 18.
- Leitura da spec, do contrato, de `docs/decisions/technical-decisions-fundacao.md` e das regras em `.agents/rules/`.
- Nenhuma variável de ambiente, dependência ou migração nova.

Cada passo segue a regra de TDD do projeto: uma fatia por vez, com o teste falhando antes do código. Todo passo termina com os gates passando.

### Stage 1: Cancelamento no backend

**1. Contrato da API** - Acrescentar a rota de cancelamento ao contrato OpenAPI de eventos e gerar de novo os tipos do frontend.

**2. Regras no domínio** - Ensinar ao evento quando ele pode ser cancelado e ao ingresso o que acontece com ele nesse caso, sem dependência de framework.

**3. Operação de cancelamento** - Criar o caso de uso que bloqueia o evento e muda evento e ingressos juntos, ou nada em caso de falha, sem carregar os ingressos.

**4. Rota do organizador** - Expor o cancelamento ao dono do evento, com as recusas e a ordem de verificações da spec.

### Stage 2: Concorrência

**5. Prova das disputas** - Levar aos gates o cancelamento simultâneo a compras e a respostas do gateway, sempre em eventos novos.

### Stage 3: Tela e documentação

**6. Cancelar na página de gestão** - Entregar a seção de cancelamento como componente próprio e incluí-la na página de evento publicado, com o tratamento de falha e de conflito da spec. A mudança na página de gestão deve ser mínima, porque outras features também a alteram.

**7. README e guia dos agentes** - Registrar que o cancelamento existe e orientar as próximas features sobre a ordem dos bloqueios.
