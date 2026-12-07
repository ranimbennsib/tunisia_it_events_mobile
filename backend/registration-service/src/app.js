const express = require('express');
const { pool } = require('./db');
const { errorHandler, notFound } = require('./errors');
const metrics = require('./metrics');
const registrations = require('./registrations');
const favorites = require('./favorites');

const app = express();

app.disable('x-powered-by');
app.use(express.json({ limit: '10kb' }));
app.use(metrics.middleware);

// Supervision : mêmes chemins que les services Spring (Eureka, Prometheus)
async function health(req, res) {
  let db = 'UP';
  try {
    await pool.query('SELECT 1');
  } catch {
    db = 'DOWN';
  }
  res.status(db === 'UP' ? 200 : 503).json({ status: db === 'UP' ? 'UP' : 'DOWN', service: 'registration-service', db });
}
app.get('/actuator/health', health);
app.get('/health', health);
app.get('/actuator/prometheus', metrics.handler);

app.use('/api/registrations', registrations);
app.use('/api/favorites', favorites);

app.use(notFound);
app.use(errorHandler);

module.exports = app;
