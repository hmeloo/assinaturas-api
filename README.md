# Assinaturas API

API REST para gerenciamento de assinaturas mensais com renovação automática. Desenvolvida em **Spring Boot 3.5.9** e **Java 21**.

## ⚡ Início Rápido

**Para rodar a aplicação, você precisa:**

1. ✅ **Docker e Docker Compose** (OBRIGATÓRIO)
2. ✅ **Arquivo `.env`** (gere com `bash scripts/gerar-env.sh`)

**Comandos básicos:**
```bash
# 0. Criar o .env com chaves JWT novas (só na primeira vez)
bash scripts/gerar-env.sh

# 1. Subir serviços obrigatórios (PostgreSQL, Redis, RabbitMQ, App)
docker compose -f docker/docker-compose.yml up -d postgres redis rabbitmq app

# 2. Aguardar alguns segundos e verificar se está rodando
docker compose -f docker/docker-compose.yml ps

# 3. Verificar saúde da aplicação
curl http://localhost:8080/actuator/health
```

✅ **Aplicação disponível em:** http://localhost:8080  
✅ **Swagger UI:** http://localhost:8080/swagger-ui.html

**⚠️ Nota:** Se quiser usar comandos `make`, você também precisará de **WSL 2.0** (Windows) ou **Linux nativo**.

**Para mais detalhes, veja a seção [Como rodar?](#como-rodar) abaixo.**

---

## O que este projeto faz?

Sistema completo de assinaturas mensais onde:
- Usuários criam assinaturas com planos (BASIC, PREMIUM, FAMILY)
- Renovação acontece automaticamente quando a assinatura vence
- Após 3 falhas de pagamento, a assinatura é suspensa
- Cancelamento mantém acesso até a data de expiração

## Como funciona?

### Regras principais

**1 assinatura ativa por usuário:**
- Garantido por constraint parcial no PostgreSQL (`UNIQUE(user_id) WHERE status='ACTIVE'`)
- Validação adicional no service antes de criar

**Renovação automática:**
- Scheduler roda diariamente (meia-noite) e identifica assinaturas vencidas
- Envia comandos para RabbitMQ (fila de mensagens)
- Consumer processa pagamento de forma assíncrona
- Usa locks para evitar processamento duplicado

**Suspensão:**
- Contador `renewalFailures` incrementa a cada falha
- Após 3 falhas, status muda para `SUSPENDED`
- Contador reseta em caso de sucesso

**Cancelamento:**
- Status muda para `CANCELED` e registra `canceledAt`
- Usuário mantém acesso até `expirationDate` (mesmo cancelado)

### Planos disponíveis

- **BASIC**: R$ 19,90/mês
- **PREMIUM**: R$ 39,90/mês
- **FAMILY**: R$ 59,90/mês

## Tecnologias

- **Java 21** - Linguagem base
- **Spring Boot 3.5.9** - Framework principal
- **PostgreSQL 16** - Banco de dados
- **Redis 7** - Cache de consultas
- **RabbitMQ 3** - Processamento assíncrono
- **Flyway** - Versionamento de schema
- **JWT (RSA)** - Autenticação/autorização
- **MapStruct** - Mapeamento DTO ↔ Entity
- **Swagger** - Documentação da API
- **Prometheus + Grafana** - Observabilidade
- **Testcontainers** - Testes de integração

## Como rodar?

### ⚠️ Pré-requisitos OBRIGATÓRIOS

**O QUE VOCÊ PRECISA:**

1. **Docker e Docker Compose** (OBRIGATÓRIO)
   - Docker Desktop ou Docker Engine instalado
   - Docker Compose v2+ (vem junto com Docker Desktop)
   - **Por que?** Todos os serviços obrigatórios rodam via Docker:
     - PostgreSQL (banco de dados)
     - Redis (cache)
     - RabbitMQ (fila de mensagens)
   
2. **Java 21 e Maven 3.9+** (para build e testes)
   - Apenas se quiser compilar/testar localmente
   - Se usar Docker, não é obrigatório (aplicação roda no container)

3. **WSL 2.0 (Windows) ou Linux nativo** (para comandos `make`)
   - ⚠️ **OPCIONAL**: Apenas se quiser usar comandos `make`
   - Se não tiver WSL/Linux, pode usar `docker compose` diretamente

**Como verificar se você tem Docker:**
```bash
docker --version
docker compose version
```

**Como verificar WSL 2.0 (apenas Windows):**
```bash
wsl --list --verbose
# Deve mostrar "VERSION 2" para sua distribuição
```

### Passo a passo

1. **Extraia o projeto (ZIP):**
```bash
# Extraia o ZIP do projeto
cd assinaturas-api
```

2. **Verifique o arquivo `.env`:**
   - ✅ Gere o `.env` com `bash scripts/gerar-env.sh` 

3. **Suba os serviços obrigatórios com Docker Compose:**
```bash
# Opção 1: Usando Makefile (requer WSL 2.0 ou Linux)
make up

# Opção 2: Usando Docker Compose diretamente (funciona em qualquer OS)
docker compose -f docker/docker-compose.yml up -d postgres redis rabbitmq app

# Aguarde alguns segundos para os serviços iniciarem
docker compose -f docker/docker-compose.yml ps
```

**Serviços obrigatórios:**
- `postgres` - PostgreSQL 16 (banco de dados)
- `redis` - Redis 7 (cache)
- `rabbitmq` - RabbitMQ 3 (fila de mensagens)
- `app` - Aplicação Spring Boot

**Serviços opcionais** (não obrigatórios para rodar a API):
- `prometheus` - Métricas (monitoramento)
- `grafana` - Dashboards (visualização)
- `sonarqube` - Análise de código

4. **Verifique se a aplicação está rodando:**
```bash
# Verifique os logs
docker compose -f docker/docker-compose.yml logs app

# Ou acesse diretamente:
curl http://localhost:8080/actuator/health
```

5. **Acesse a aplicação:**
- API: http://localhost:8080
- Swagger: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health

### Comandos úteis

#### Usando Docker Compose (funciona em qualquer OS):

```bash
# Subir serviços obrigatórios
docker compose -f docker/docker-compose.yml up -d postgres redis rabbitmq app

# Subir todos os serviços (incluindo opcionais)
docker compose -f docker/docker-compose.yml up -d

# Parar todos os serviços
docker compose -f docker/docker-compose.yml down

# Ver logs da aplicação
docker compose -f docker/docker-compose.yml logs -f app

# Ver status dos serviços
docker compose -f docker/docker-compose.yml ps

# Parar e remover volumes (limpa dados)
docker compose -f docker/docker-compose.yml down -v
```

#### Usando Makefile (requer WSL 2.0 ou Linux):

```bash
make build          # Builda aplicação (JAR + Docker image)
make up             # Sobe todos os serviços
make down           # Para todos os serviços
make logs           # Logs da aplicação
make test           # Roda todos os testes
make test-unit      # Roda apenas testes unitários
make test-integration # Roda apenas testes de integração
make sonar-test          # Análise SonarQube (requer SONAR_TOKEN)
make clean          # Limpa build e containers
```

**⚠️ Nota sobre Makefile:** Requer WSL 2.0 (Windows) ou Linux nativo. Se não tiver, use os comandos `docker compose` acima.

## Endpoints principais

### Autenticação
- `POST /auth/token` - Gera token JWT (público)

### Usuários
- `POST /users` - Cria usuário (público)
- `GET /users/{userId}` - Busca usuário (JWT, scope: `read:users`)

### Assinaturas
- `POST /users/{userId}/subscriptions` - Cria assinatura (JWT, scope: `write:subscriptions`)
- `GET /users/{userId}/subscriptions/active` - Busca assinatura ativa (JWT, cache Redis)
- `POST /users/{userId}/subscriptions/{subscriptionId}/cancel` - Cancela assinatura (JWT)

## Arquitetura

Estrutura MVC padrão do Spring Boot:

```
src/main/java/br/com/assinaturas/
├── controller/     # Endpoints REST
├── service/         # Regras de negócio
├── repository/      # Acesso a dados
├── entity/         # Entidades JPA
├── dto/            # Request/Response
├── mapper/         # Conversão DTO ↔ Entity
├── scheduler/      # Tarefas agendadas
├── messaging/      # RabbitMQ (producer/consumer)
├── config/         # Configurações
├── exception/      # Tratamento de erros
└── observability/  # Logs, métricas, request-id
```

## Estrutura do Projeto

```
assinaturas-api/
├── .env.example            # Modelo das variáveis de ambiente
├── docker/
│   ├── docker-compose.yml  # Orquestração de serviços
│   └── Dockerfile          # Imagem da aplicação
├── src/                    # Código-fonte
├── pom.xml                 # Dependências Maven
├── Makefile                # Comandos úteis (requer WSL/Linux)
└── README.md               # Este arquivo
```

## Concorrência e Performance

**Proteções contra concorrência:**
- `FOR UPDATE SKIP LOCKED` no scheduler (permite múltiplas instâncias)
- `@Lock(PESSIMISTIC_WRITE)` na renovação (garante exclusividade)
- Constraint parcial PostgreSQL (garante 1 ACTIVE no banco)

**Otimizações:**
- Cache Redis (TTL 60s) para consultas frequentes
- Índices no banco para queries otimizadas
- Queries nativas quando necessário (ex: `FOR UPDATE SKIP LOCKED`)

## Observabilidade

**Logs:**
- Formato JSON estruturado
- Request ID em todas as requisições (correlação)
- Níveis configuráveis por pacote

**Métricas:**
- Prometheus: renovações, falhas, suspensões, criações, cancelamentos
- Endpoint: `/actuator/prometheus`
- Grafana com dashboards pré-configurados

**Health Checks:**
- Endpoint: `/actuator/health`
- Verifica dependências (banco, Redis, RabbitMQ)

## Testes

**Unitários:**
- Cobertura de regras de negócio, validações, edge cases
- Comando: `mvn test` ou `make test-unit`

**Integração:**
- Testcontainers (PostgreSQL, RabbitMQ, Redis)
- Testa endpoints REST, JWT, Flyway, concorrência
- Comando: `mvn verify` ou `make test-integration`

## URLs dos Serviços

- **API:** http://localhost:8080
- **Swagger:** http://localhost:8080/swagger-ui.html
- **Health:** http://localhost:8080/actuator/health
- **Prometheus:** http://localhost:8080/actuator/prometheus
- **RabbitMQ Management:** http://localhost:15672 (guest/guest)
- **Redis Commander:** http://localhost:8082
- **Grafana:** http://localhost:3001 (admin/admin)
- **SonarQube:** http://localhost:9001 (admin/admin)

## Troubleshooting

**Docker não inicia:**
- Verifique se Docker Desktop está rodando (Windows/Mac)
- Verifique se Docker está instalado: `docker --version`
- Reinicie Docker Desktop se necessário

**Aplicação não inicia:**
- Verifique se serviços obrigatórios estão rodando:
  ```bash
  docker compose -f docker/docker-compose.yml ps
  # Deve mostrar: postgres, redis, rabbitmq, app (todos "Up")
  ```
- Verifique logs: `docker compose -f docker/docker-compose.yml logs app`
- Aguarde alguns segundos após subir (serviços precisam iniciar)

**Erro "Chave pública JWT não configurada":**
- Verifique se o `.env` existe; se não, rode `bash scripts/gerar-env.sh`
- Se necessário, ajuste `JWT_PRIVATE_KEY_PATH` e `JWT_PUBLIC_KEY_PATH` no `.env`
- Ou use `JWT_PRIVATE_KEY_BASE64` e `JWT_PUBLIC_KEY_BASE64`

**Erro "Active subscription already exists":**
- Esperado! Constraint parcial garante 1 ACTIVE por usuário
- Cancele a assinatura atual antes de criar nova

**Cache não funciona:**
- Verifique se Redis está rodando: `docker compose -f docker/docker-compose.yml ps redis`
- Se não estiver, suba: `docker compose -f docker/docker-compose.yml up -d redis`

**Como verificar se há cache no Redis:**
- **Via Redis Commander (interface web):** http://localhost:8082
  - Procure por chaves que começam com `activeSubscription::`
  - Formato: `activeSubscription::active:{userId}`
  - Exemplo: `activeSubscription::active:550e8400-e29b-41d4-a716-446655440001`
- **Via terminal:**
  ```bash
  docker compose -f docker/docker-compose.yml exec redis redis-cli
  KEYS activeSubscription::*
  ```
- **Como gerar cache:**
  - Faça uma requisição `GET /users/{userId}/subscriptions/active` (com token JWT)
  - O cache é criado automaticamente e expira em 60 segundos (TTL)
  - O cache é invalidado quando você cria ou cancela uma assinatura

**Renovação não acontece:**
- Verifique logs do scheduler: `docker compose -f docker/docker-compose.yml logs app | grep scheduler`
- Verifique queue no RabbitMQ: http://localhost:15672 (guest/guest)
- Verifique se RabbitMQ está rodando: `docker compose -f docker/docker-compose.yml ps rabbitmq`

**Porta 8080 já em uso:**
- Pare outros serviços na porta 8080
- Ou altere `SERVER_PORT` no `.env`

**Comandos `make` não funcionam:**
- ⚠️ **Isso é esperado no Windows sem WSL!**
- Use comandos `docker compose -f docker/docker-compose.yml` diretamente (funciona em qualquer OS)
- Ou instale WSL 2.0: `wsl --install`

## Payment Gateway (Simulado)

Para testes, o gateway de pagamento é determinístico:

- `PAYMENT_MODE=ALWAYS_SUCCESS` - Sempre sucesso
- `PAYMENT_MODE=ALWAYS_FAIL` - Sempre falha
- `PAYMENT_MODE=FAIL_THEN_SUCCEED` - Falha até `PAYMENT_MAX_FAILURES_BEFORE_SUCCESS`, depois sucesso

Exemplo: `PAYMENT_MODE=FAIL_THEN_SUCCEED` + `PAYMENT_MAX_FAILURES_BEFORE_SUCCESS=2` → falha nas 2 primeiras tentativas, depois sucesso.

**Importante:** O gateway usa `renewalFailures` (não estado em memória), então é determinístico e testável.

## Informações Importantes

### Arquivo `.env`

- ✅ Gerado a partir do `.env.example` com `bash scripts/gerar-env.sh`; não é versionado
- Contém configurações necessárias para rodar a aplicação
- Principais variáveis:
  - `JWT_PRIVATE_KEY_PATH` / `JWT_PUBLIC_KEY_PATH` - Chaves RSA para JWT
  - `DB_HOST`, `DB_USER`, `DB_PASSWORD` - Configurações do PostgreSQL
  - `REDIS_HOST`, `REDIS_PASSWORD` - Configurações do Redis
  - `RABBITMQ_HOST`, `RABBITMQ_USER`, `RABBITMQ_PASSWORD` - Configurações do RabbitMQ

### Docker e Docker Compose

- ✅ **OBRIGATÓRIO:** Docker e Docker Compose são necessários para rodar os serviços
- Todos os serviços obrigatórios (PostgreSQL, Redis, RabbitMQ) rodam via Docker
- O arquivo `docker-compose.yml` está em `docker/docker-compose.yml`
- A aplicação também pode rodar via Docker (recomendado)

### Estrutura do Projeto

Este projeto vem em formato **ZIP** 

- ✅ `.env.example` incluído (configurações)
- ✅ `docker/docker-compose.yml` - Orquestração de serviços
- ✅ Código-fonte completo
- ✅ Makefile para facilitar comandos (requer WSL/Linux)

## Licença

Este projeto foi desenvolvido como parte de um desafio técnico.
