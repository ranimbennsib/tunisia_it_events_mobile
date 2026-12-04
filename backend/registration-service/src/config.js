require('dotenv').config();

// Priorité : variable d'environnement > Config Service > valeur par défaut.
// Les valeurs sont lues à l'appel (config.x), jamais copiées à l'import,
// car load() remplit l'objet après la lecture du Config Service.
const config = {
  port: 8084,
  db: { host: 'localhost', port: 5440, database: 'registration_db', user: 'postgres', password: 'postgres' },
  kafka: { enabled: true, brokers: ['localhost:9092'], groupId: 'registration-service' },
  eureka: { enabled: true, url: 'http://localhost:8761/eureka', appName: 'REGISTRATION-SERVICE', instanceHost: 'localhost', instanceIp: '127.0.0.1' },
  keycloak: { issuer: 'http://localhost:8180/realms/tunisia-events', jwksUri: null },
  eventServiceUrl: 'http://localhost:8083',
  accountServiceUrl: 'http://localhost:8081',
  configServer: { enabled: true, url: 'http://localhost:9999' },
};

const bool = (v) => String(v).toLowerCase() !== 'false';

// Lit http://<config-server>/registration-service/default (les fichiers de backend/config-repo)
async function fetchRemote() {
  const base = process.env.CONFIG_SERVER_URL || config.configServer.url;
  const enabled = process.env.CONFIG_SERVER_ENABLED === undefined
    ? config.configServer.enabled : bool(process.env.CONFIG_SERVER_ENABLED);
  if (!enabled) return {};

  for (let attempt = 1; attempt <= 3; attempt++) {
    try {
      const res = await fetch(`${base}/registration-service/default`, { signal: AbortSignal.timeout(3000) });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const body = await res.json();
      const props = {};
      // propertySources : du plus prioritaire au moins prioritaire
      for (const source of [...(body.propertySources || [])].reverse()) Object.assign(props, source.source);
      console.log(`Config Service: ${Object.keys(props).length} propriétés chargées depuis ${base}`);
      return props;
    } catch (err) {
      console.warn(`Config Service indisponible (essai ${attempt}/3) : ${err.message}`);
      await new Promise((r) => setTimeout(r, 1000));
    }
  }
  console.warn('Config Service ignoré : valeurs par défaut et variables d\'environnement utilisées');
  return {};
}

async function load() {
  const remote = await fetchRemote();
  const env = process.env;
  const pick = (envKey, remoteKey, fallback) => env[envKey] ?? remote[remoteKey] ?? fallback;

  config.port = Number(pick('PORT', 'server.port', config.port));
  config.db = {
    host: pick('DB_HOST', 'db.host', config.db.host),
    port: Number(pick('DB_PORT', 'db.port', config.db.port)),
    database: pick('DB_NAME', 'db.name', config.db.database),
    user: pick('DB_USER', 'db.user', config.db.user),
    password: String(pick('DB_PASSWORD', 'db.password', config.db.password)),
  };
  config.kafka.brokers = String(pick('KAFKA_BROKERS', 'spring.kafka.bootstrap-servers', config.kafka.brokers.join(',')))
    .split(',').map((s) => s.trim());
  config.kafka.enabled = bool(pick('KAFKA_ENABLED', 'kafka.enabled', config.kafka.enabled));
  config.eureka.enabled = bool(pick('EUREKA_ENABLED', 'eureka.enabled', config.eureka.enabled));
  config.eureka.url = pick('EUREKA_URL', 'eureka.client.service-url.defaultZone', config.eureka.url).replace(/\/$/, '');
  config.eureka.instanceHost = pick('EUREKA_INSTANCE_HOST', 'eureka.instance.hostname', config.eureka.instanceHost);
  config.eureka.instanceIp = pick('EUREKA_INSTANCE_IP', 'eureka.instance.ip-address', config.eureka.instanceIp);
  config.keycloak.issuer = pick('KEYCLOAK_ISSUER', 'spring.security.oauth2.resourceserver.jwt.issuer-uri', config.keycloak.issuer);
  config.keycloak.jwksUri = pick('KEYCLOAK_JWKS_URI', 'keycloak.jwks-uri', `${config.keycloak.issuer}/protocol/openid-connect/certs`);
  config.eventServiceUrl = pick('EVENT_SERVICE_URL', 'registration.event-service-url', config.eventServiceUrl);
  config.accountServiceUrl = pick('ACCOUNT_SERVICE_URL', 'registration.account-service-url', config.accountServiceUrl);
  return config;
}

config.load = load;
module.exports = config;
