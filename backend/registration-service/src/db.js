const { Pool } = require('pg');
const config = require('./config');

let real = null;

// Le pool est créé après la lecture de la configuration ; le reste du code
// utilise toujours "pool.query" / "pool.connect" comme avant.
const pool = {
  query: (...args) => real.query(...args),
  connect: () => real.connect(),
};

async function initDb() {
  real = new Pool(config.db);

  await real.query(`
    CREATE TABLE IF NOT EXISTS registrations (
      id SERIAL PRIMARY KEY,
      event_id BIGINT NOT NULL,
      user_id VARCHAR(64) NOT NULL,           -- "sub" du jeton Keycloak
      participant_name VARCHAR(200),
      participant_email VARCHAR(200),
      status VARCHAR(20) NOT NULL,            -- CONFIRMED | CANCELLED
      created_at TIMESTAMP NOT NULL DEFAULT NOW(),
      UNIQUE (event_id, user_id)
    )
  `);
  await real.query('CREATE INDEX IF NOT EXISTS idx_registrations_event ON registrations (event_id, status)');

  await real.query(`
    CREATE TABLE IF NOT EXISTS favorites (
      id SERIAL PRIMARY KEY,
      user_id VARCHAR(64) NOT NULL,
      event_id BIGINT NOT NULL,
      created_at TIMESTAMP NOT NULL DEFAULT NOW(),
      UNIQUE (user_id, event_id)
    )
  `);
}

async function closeDb() {
  if (real) await real.end();
}

module.exports = { pool, initDb, closeDb };
