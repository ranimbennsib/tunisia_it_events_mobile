# registration-service (Express.js)

Inscriptions aux événements et favoris. Porte le critère « Web service REST avec un autre framework que Spring Boot ».

## Ce que couvre ce service dans le barème
| Critère | Où |
|---|---|
| REST autre que Spring Boot | Express 5, JSON, `src/registrations.js`, `src/favorites.js` |
| Eureka (client) | `src/eureka.js` : enregistrement, heartbeat, désinscription, recherche d'instances |
| Config (client) | `src/config.js` : lit `registration-service.properties` via le Config Service (variables d'env prioritaires) |
| Circuit Breaker | `src/eventClient.js` (opossum) : appel à l'Event Service, réponse de secours 503 |
| Communication synchrone | appels REST vers event-service et account-service, adresses trouvées via Eureka |
| Communication asynchrone (Kafka) | `src/messaging.js` : consomme `event.cancelled`, `event.updated` ; publie `registration.confirmed`, `registration.cancelled` |
| Keycloak / OAuth2 | `src/auth.js` : signature (JWKS), émetteur, rôles `realm_access.roles` |
| Prometheus | `GET /actuator/prometheus` (mêmes noms que Spring : `http_server_requests_seconds`) |
| Tempo | `src/tracing.js` (OpenTelemetry), activé avec `OTEL_ENABLED=true` |
| Docker | `Dockerfile` |
| Postman | `postman/registration-service.postman_collection.json` |

## Routes
| Méthode | Route | Accès |
|---|---|---|
| POST | `/api/registrations` `{ "eventId": 4 }` | USER |
| GET | `/api/registrations/me` | USER |
| DELETE | `/api/registrations/{id}` | USER (propriétaire) |
| GET | `/api/registrations/event/{id}/count` | public (appelé par l'Event Service) |
| GET | `/api/registrations/event/{id}` | ORGANIZER propriétaire ou ADMIN |
| GET / POST / DELETE | `/api/favorites`, `/api/favorites/{eventId}` | USER |
| GET | `/actuator/health`, `/actuator/prometheus` | public |

Erreurs : `{ "error": "message" }`, comme les services Spring.

## Lancer
Docker (Postgres, Kafka, Keycloak), Eureka et Config Service doivent tourner. La base `registration_db` existe déjà (script `init-databases.sql`).
```
npm install
npm start
```
Les tables se créent au démarrage. Le service démarre même si Config, Eureka ou Kafka sont arrêtés (il réessaie Kafka toutes les 10 s).

## Tests
```
TEST_DB_PORT=5440 npm test
```
Vrai PostgreSQL + faux Keycloak, Event Service, Account Service, Eureka, Config Service (15 vérifications).

## Dans Docker (docker-compose)
```yaml
  registration-service:
    build: ../backend/registration-service
    container_name: tunisia-registration
    depends_on: [postgres, kafka, keycloak]
    ports: ["8084:8084"]
    environment:
      CONFIG_SERVER_URL: http://config-service:9999
      DB_HOST: postgres
      DB_PORT: 5432
      KAFKA_BROKERS: kafka:29092
      EUREKA_URL: http://eureka-server:8761/eureka
      EUREKA_INSTANCE_HOST: registration-service
      EUREKA_INSTANCE_IP: registration-service
      KEYCLOAK_ISSUER: http://localhost:8180/realms/tunisia-events   # émetteur écrit dans les jetons
      KEYCLOAK_JWKS_URI: http://keycloak:8080/realms/tunisia-events/protocol/openid-connect/certs
      EVENT_SERVICE_URL: http://event-service:8083
      ACCOUNT_SERVICE_URL: http://account-service:8081
```
