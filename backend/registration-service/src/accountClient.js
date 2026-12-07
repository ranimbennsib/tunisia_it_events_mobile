const config = require('./config');
const eureka = require('./eureka');
const { HttpError } = require('./errors');

// Identifiant numérique du compte de l'utilisateur connecté (celui que l'Event Service
// enregistre comme organizerId). On transmet son propre jeton à l'Account Service.
async function getMyAccountId(authorizationHeader) {
  const base = (await eureka.resolve('account-service')) || config.accountServiceUrl;
  let res;
  try {
    res = await fetch(`${base}/api/accounts/me`, {
      headers: { Authorization: authorizationHeader },
      signal: AbortSignal.timeout(5000),
    });
  } catch {
    throw new HttpError(503, 'Account service unavailable');
  }
  if (!res.ok) throw new HttpError(503, 'Account service unavailable');
  const account = await res.json();
  return Number(account.id);
}

module.exports = { getMyAccountId };
