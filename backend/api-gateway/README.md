# API Gateway (Spring Cloud Gateway)

Point d'entrée unique du backend : **http://localhost:8089** (le frontend et l'application mobile n'appellent que ce port).

| Élément | Où |
|---|---|
| Routes, CORS, circuit breaker, Keycloak | `backend/config-repo/api-gateway.yml` (servi par le Config Service) |
| Sécurité (jeton Keycloak, rôles) | `config/SecurityConfig.java` |
| Réponse de secours du circuit breaker | `controller/FallbackController.java` |
| Journal + en-tête `X-Request-Id` | `filter/RequestLoggingFilter.java` |

## Démarrage (ordre)

1. `infra` : `docker compose up -d` (Postgres, Kafka, Keycloak)
2. `eureka-server` (8761), puis `config-service` (9999)
3. Les services métier (account 8081, event 8083, …)
4. `api-gateway` : `./mvnw spring-boot:run`

Le Config Service lit le dépôt Git local : **commitez** `config-repo/api-gateway.yml` (branche `main`) avant de lancer la gateway, sinon elle démarre sans routes.

## Routes

| Chemins | Service (nom Eureka) |
|---|---|
| `/api/auth/**`, `/api/accounts/**`, `/api/admin/accounts/**` | `account-service` |
| `/api/profiles/**`, `/api/admin/profiles/**` | `profile-service` |
| `/api/events/**`, `/api/admin/events/**`, `/api/organizers/*/events/**` | `event-service` |
| `/api/registrations/**`, `/api/favorites/**`, `/api/admin/registrations/**` | `registration-service` |
| `/internal/**` | jamais exposé (refusé) |

## À respecter par chaque service

- **Nom Eureka exact** : `spring.application.name=profile-service` ; pour le service Express, `app: 'registration-service'` dans eureka-js-client. Un autre nom = 503 (fallback).
- **Garder le préfixe `/api/...`** dans les contrôleurs : la gateway ne retire aucun préfixe.
- **Nouvelle famille de chemins** : ajouter le chemin dans le `Path=` de la route du service dans `api-gateway.yml`.
- Le jeton `Authorization: Bearer …` est transmis tel quel : chaque service le revalide (resource server Keycloak).

## Sécurité à la gateway

- Publiques : `POST /api/auth/register`, `GET /api/events/**` (dont la météo), `POST /api/events/images/logo`, `GET /api/profiles/organizers/*`, `GET /api/registrations/event/*/count`, `/actuator/**`
- `/api/admin/**` : rôle ADMIN · `/api/organizers/**` : rôle ORGANIZER · le reste : jeton valide

## Circuit breaker

Chaque route a son circuit breaker (Resilience4j). Si un service est arrêté, absent d'Eureka ou trop lent (> 8 s), la gateway répond **503** avec un JSON clair au lieu d'une erreur brute. Après 50 % d'échecs sur 10 appels, le circuit s'ouvre 10 s.

Supervision : `/actuator/gateway/routes`, `/actuator/circuitbreakers`, `/actuator/health`, `/actuator/prometheus`.
