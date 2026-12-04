require('./tracing');

const config = require('./config');
const { initDb, closeDb } = require('./db');
const eureka = require('./eureka');
const messaging = require('./messaging');

async function start() {
  await config.load();                 // 1. configuration (Config Service + variables d'environnement)
  await initDb();                      // 2. base de données
  console.log(`Connected to database ${config.db.database} on ${config.db.host}:${config.db.port}`);

  const app = require('./app');
  const server = app.listen(config.port, async () => {
    console.log(`registration-service listening on port ${config.port}`);
    console.log(`Event service (secours): ${config.eventServiceUrl} | Keycloak: ${config.keycloak.issuer}`);
    await eureka.start();              // 3. enregistrement dans Eureka
    messaging.start();                 // 4. Kafka (réessaie tout seul si indisponible)
  });

  let closing = false;
  async function shutdown() {
    if (closing) return;
    closing = true;
    console.log('Arrêt en cours...');
    await eureka.stop();
    await messaging.stop();
    server.close(async () => {
      await closeDb();
      process.exit(0);
    });
    setTimeout(() => process.exit(0), 5000).unref();
  }
  process.on('SIGINT', shutdown);
  process.on('SIGTERM', shutdown);
}

start().catch((err) => {
  console.error('Failed to start:', err.message);
  process.exit(1);
});
