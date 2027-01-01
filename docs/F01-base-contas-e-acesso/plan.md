# Implementation Plan: Base, contas e acesso

**Prerequisites:**
- Docker com Compose e Git no host; Node LTS no host só para escolher porta em worktree.
- Em container: Java 25, Maven, Node 24 e Postgres 18. Spring Boot 4.2, Angular 22.
- Leitura da spec, do contrato, de `docs/decisions/technical-decisions-fundacao.md` e das regras em `.agents/rules/`.
- Nenhuma variável de ambiente é obrigatória. `WEB_PORT` é opcional.

Cada passo segue a regra de TDD do projeto: uma fatia por vez, com o teste falhando antes do código.

### Stage 1: Esqueleto executável

**1. Projetos e imagem do produto** - Criar os projetos de backend e frontend e a imagem única que compila os dois e serve a tela pelo backend. Ao final, a página inicial abre no navegador a partir do container.

**2. Ambiente e scripts de subir e derrubar** - Montar o ambiente com produto e banco e os scripts de subida e derrubada, com a escolha de porta e as falhas descritas na spec. Clone principal e worktree precisam conviver no ar.

**3. Gates** - Criar o script de gates com ambiente próprio e descartável, já executando os testes e as checagens existentes dos dois lados. A partir daqui, todo passo termina com os gates passando.

### Stage 2: Contas no backend

**4. Contrato da API e geração de tipos** - Escrever o contrato OpenAPI das rotas desta feature, gerar os tipos do frontend e incluir nos gates a conferência de que estão atualizados.

**5. Domínio de contas** - Modelar conta, papel, e-mail e senha com suas regras, sem dependência de framework, junto com o teste de arquitetura que protege essa separação.

**6. Persistência e cadastro** - Criar as tabelas, o repositório e o caso de uso de cadastro, com os erros do contrato e a garantia de um e-mail por conta mesmo em cadastros simultâneos.

**7. Sessão e controle de acesso** - Entregar login, consulta da sessão, logout, proteção contra requisição forjada e a restrição da área de organizador por papel, com o formato único de erro.

**8. Seed** - Garantir as contas e a chave de parceiro na subida e por comando próprio, sem duplicar nem alterar o que já existe.

### Stage 3: Telas

**9. Sessão no frontend e moldura** - Criar o estilo base descrito na spec, o serviço de sessão, a navegação comum, a guarda da área de organizador e o tratamento de sessão encerrada.

**10. Cadastro e login** - Entregar as duas páginas ligadas à API, com as mensagens de erro da spec e a volta ao endereço pedido antes do login.

**11. Área de organizador** - Entregar a página restrita, acessível por navegação, endereço direto e recarga, e o aviso para quem não tem acesso.

### Stage 4: Documentação

**12. README e guia dos agentes** - Preencher comandos, endereços, credenciais, chave de parceiro e mapa dos artefatos, e atualizar a situação do projeto no guia dos agentes. O que depende de outras features continua marcado como pendente.
