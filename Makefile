-include .env
export

.PHONY: help build build-test up down logs restart deploy test clean setup-all infra-up grafana-up prometheus-up sonarqube-up

help:
	@echo "⚠️  IMPORTANTE: Este Makefile requer WSL 2.0 (Windows) ou Linux nativo"
	@echo ""
	@echo "Comandos disponíveis:"
	@echo "  make setup-all         - Setup completo (infra + app + observability)"
	@echo "  make build             - Builda a aplicação sem testes (JAR + Docker image)"
	@echo "  make build-test        - Builda a aplicação com testes (JAR + Docker image)"
	@echo "  make up                - Builda e sobe tudo (infra + app)"
	@echo "  make infra-up          - Sobe apenas infraestrutura (DB, Redis, RabbitMQ)"
	@echo "  make prometheus-up     - Sobe Prometheus para métricas"
	@echo "  make grafana-up        - Sobe Grafana com dashboards provisionados"
	@echo "  make sonarqube-up      - Sobe SonarQube para análise de código"
	@echo "  make down              - Para todos os serviços"
	@echo "  make logs              - Mostra logs dos serviços"
	@echo "  make restart           - Reinicia os serviços"
	@echo "  make deploy            - Builda e faz deploy completo"
	@echo "  make test              - Roda todos os testes (unitários + integração)"
	@echo "  make test-unit         - Roda apenas testes unitários"
	@echo "  make test-integration  - Roda apenas testes de integração"
	@echo "  make sonar-test        - Executa análise SonarQube (requer SONAR_TOKEN)"
	@echo "  make clean             - Limpa tudo (build + containers + volumes)"

build:
	@echo "Buildando aplicação (sem testes)..."
	mvn clean package -DskipTests
	@echo "Buildando imagem Docker..."
	@docker compose -f docker/docker-compose.yml build app 2>/dev/null || docker-compose -f docker/docker-compose.yml build app
	@echo "Build concluído!"

build-test:
	@echo "Buildando aplicação com testes..."
	mvn clean package
	@echo "Buildando imagem Docker..."
	@docker compose -f docker/docker-compose.yml build app 2>/dev/null || docker-compose -f docker/docker-compose.yml build app
	@echo "Build com testes concluído!"

setup-all: infra-up prometheus-up grafana-up sonarqube-up
	@echo "Subindo aplicação..."
	@docker compose -f docker/docker-compose.yml up -d app 2>/dev/null || docker-compose -f docker/docker-compose.yml up -d app
	@echo "Aguardando aplicação ficar pronta..."
	@sleep 15
	@docker compose -f docker/docker-compose.yml ps 2>/dev/null || docker-compose -f docker/docker-compose.yml ps
	@echo ""
	@echo "Setup completo!"
	@echo "API: http://localhost:8080"
	@echo "Swagger: http://localhost:8080/swagger-ui.html"
	@echo "Actuator: http://localhost:8080/actuator"
	@echo "Prometheus: http://localhost:9090"
	@echo "Grafana: http://localhost:3001 (admin/admin)"
	@echo "RabbitMQ: http://localhost:15672 (guest/guest)"
	@echo "Redis Commander: http://localhost:8082"
	@echo "SonarQube: http://localhost:9001 (admin/admin)"

up:
	@echo "Subindo infraestrutura e aplicação..."
	@docker compose -f docker/docker-compose.yml up -d 2>/dev/null || docker-compose -f docker/docker-compose.yml up -d
	@echo "Aguardando serviços ficarem prontos..."
	@sleep 10
	@docker compose -f docker/docker-compose.yml ps 2>/dev/null || docker-compose -f docker/docker-compose.yml ps
	@echo ""
	@echo "Aplicação rodando em: http://localhost:8080"
	@echo "Swagger: http://localhost:8080/swagger-ui.html"
	@echo "Grafana: http://localhost:3001 (admin/admin)"
	@echo "RabbitMQ: http://localhost:15672 (guest/guest)"
	@echo "Redis Commander: http://localhost:8082"

infra-up:
	@echo "Subindo infraestrutura (PostgreSQL, Redis, RabbitMQ)..."
	@docker compose -f docker/docker-compose.yml up -d postgres redis rabbitmq 2>/dev/null || docker-compose -f docker/docker-compose.yml up -d postgres redis rabbitmq
	@echo "Aguardando serviços ficarem prontos..."
	@sleep 10
	@echo "Infraestrutura pronta!"

prometheus-up:
	@echo "Subindo Prometheus..."
	@docker compose -f docker/docker-compose.yml up -d prometheus 2>/dev/null || docker-compose -f docker/docker-compose.yml up -d prometheus
	@echo "Aguardando Prometheus ficar pronto..."
	@sleep 5
	@echo "Prometheus rodando em: http://localhost:9090"

grafana-up:
	@echo "Subindo Grafana com dashboards provisionados..."
	@docker compose -f docker/docker-compose.yml up -d grafana 2>/dev/null || docker-compose -f docker/docker-compose.yml up -d grafana
	@echo "Aguardando Grafana ficar pronto..."
	@sleep 5
	@echo "Grafana rodando em: http://localhost:3001 (admin/admin)"
	@echo "Dashboards já estão provisionados automaticamente!"

sonarqube-up:
	@echo "Subindo SonarQube..."
	@docker compose -f docker/docker-compose.yml up -d sonar-db sonarqube 2>/dev/null || docker-compose -f docker/docker-compose.yml up -d sonar-db sonarqube
	@echo "Aguardando SonarQube ficar pronto (pode levar alguns minutos)..."
	@sleep 10
	@echo "SonarQube rodando em: http://localhost:9001 (admin/admin)"

down:
	@docker compose -f docker/docker-compose.yml down 2>/dev/null || docker-compose -f docker/docker-compose.yml down
	@echo "Serviços parados."

logs:
	@docker compose -f docker/docker-compose.yml logs -f app 2>/dev/null || docker-compose -f docker/docker-compose.yml logs -f app

restart:
	@docker compose -f docker/docker-compose.yml restart app 2>/dev/null || docker-compose -f docker/docker-compose.yml restart app
	@echo "Aplicação reiniciada."

deploy: test build
	@echo "Build concluído! Execute 'make up' para subir os serviços."

test:
	mvn clean test verify

test-unit:
	@echo "Executando testes unitários..."
	@mvn clean test

test-integration:
	@echo "Executando testes de integração..."
	@mvn clean verify -DskipTests

sonar-test:
	@if [ -z "$(SONAR_TOKEN)" ] && [ -z "$$SONAR_TOKEN" ]; then \
		echo "Token do SonarQube nao configurado!"; \
		echo ""; \
		echo "Configure o token no arquivo .env:"; \
		echo "  SONAR_TOKEN=seu_token_aqui"; \
		echo ""; \
		echo "Para obter o token:"; \
		echo "  1. Certifique-se que o SonarQube esta rodando: make sonarqube-up"; \
		echo "  2. Acesse http://localhost:9001"; \
		echo "  3. Login: admin/admin (na primeira vez, sera solicitado alterar a senha)"; \
		echo "  4. My Account > Security > Generate Token"; \
		echo ""; \
		exit 1; \
	fi
	@echo "Executando analise SonarQube..."
	@mvn sonar:sonar -Dsonar.token=$(SONAR_TOKEN) -Dsonar.host.url=http://localhost:9001
	@echo "Analise concluida! Verifique em http://localhost:9001"

clean:
	mvn clean
	@docker compose -f docker/docker-compose.yml down -v 2>/dev/null || docker-compose -f docker/docker-compose.yml down -v
	@echo "Limpeza concluída."
