const CircuitBreaker = require('opossum');
const config = require('./config');
const eureka = require('./eureka');
const { HttpError } = require('./errors');

// Appel HTTP brut vers l'Event Service (adresse trouvée via Eureka, sinon adresse de secours).
// Le 404 est une réponse normale (événement inconnu) : il ne doit pas compter comme une panne.
async function fetchEvent(id) {
  const base = (await eureka.resolve('event-service')) || config.eventServiceUrl;
  const res = await fetch(`${base}/api/events/${id}`, { signal: AbortSignal.timeout(5000) });
  if (res.status === 404) return null;
  if (!res.ok) throw new Error(`Event service HTTP ${res.status}`);
  return res.json();
}

// Circuit breaker : après 50 % d'échecs (5 appels minimum), le circuit s'ouvre 10 s.
const breaker = new CircuitBreaker(fetchEvent, {
  timeout: 6000,
  errorThresholdPercentage: 50,
  volumeThreshold: 5,
  resetTimeout: 10000,
});
breaker.on('open', () => console.warn('Circuit breaker event-service : OUVERT'));
breaker.on('halfOpen', () => console.warn('Circuit breaker event-service : semi-ouvert'));
breaker.on('close', () => console.log('Circuit breaker event-service : fermé'));
// Réponse de secours : service indisponible
breaker.fallback(() => { throw new HttpError(503, 'Event service unavailable'); });

async function getEvent(id) {
  return breaker.fire(id);
}

module.exports = { getEvent, breaker };
