const client = require('prom-client');

// Mêmes noms que Spring Boot (http_server_requests_seconds) pour réutiliser
// les tableaux de bord Grafana des services Spring.
client.collectDefaultMetrics();

const httpDuration = new client.Histogram({
  name: 'http_server_requests_seconds',
  help: 'Durée des requêtes HTTP',
  labelNames: ['method', 'uri', 'status'],
  buckets: [0.005, 0.01, 0.025, 0.05, 0.1, 0.25, 0.5, 1, 2.5, 5],
});

const registrationsTotal = new client.Counter({
  name: 'registrations_total',
  help: 'Inscriptions par action',
  labelNames: ['action'],   // created | cancelled | event_cancelled
});

function middleware(req, res, next) {
  const end = httpDuration.startTimer();
  res.on('finish', () => {
    const uri = req.route ? `${req.baseUrl}${req.route.path}` : 'UNKNOWN';
    end({ method: req.method, uri, status: res.statusCode });
  });
  next();
}

async function handler(req, res) {
  res.set('Content-Type', client.register.contentType);
  res.send(await client.register.metrics());
}

module.exports = { middleware, handler, registrationsTotal };
