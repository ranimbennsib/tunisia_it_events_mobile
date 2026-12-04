const { createRemoteJWKSet, jwtVerify } = require('jose');
const config = require('./config');
const { HttpError } = require('./errors');

let jwks = null;

// Vérifie la signature (clés publiques de Keycloak, RS256) et l'émetteur du jeton.
async function verifyToken(token) {
  if (!jwks) jwks = createRemoteJWKSet(new URL(config.keycloak.jwksUri), { cooldownDuration: 10000 });
  const { payload } = await jwtVerify(token, jwks, { issuer: config.keycloak.issuer });
  return payload;
}

async function authenticate(req, res, next) {
  const header = req.headers.authorization || '';
  const [scheme, token] = header.split(' ');
  if (scheme !== 'Bearer' || !token) {
    throw new HttpError(401, 'Missing or invalid Authorization header');
  }

  let payload;
  try {
    payload = await verifyToken(token);
  } catch (err) {
    console.warn('JWT verification failed:', err.code || err.message);
    throw new HttpError(401, 'Invalid or expired token');
  }

  // Les rôles Keycloak sont dans realm_access.roles
  req.user = {
    id: payload.sub,                               // identifiant Keycloak (UUID)
    roles: payload.realm_access?.roles || [],
    email: payload.email || null,
    name: [payload.given_name, payload.family_name].filter(Boolean).join(' ') || payload.preferred_username || null,
  };
  next();
}

function requireRole(...roles) {
  return (req, res, next) => {
    if (!req.user || !roles.some((r) => req.user.roles.includes(r))) {
      throw new HttpError(403, 'Forbidden');
    }
    next();
  };
}

module.exports = { authenticate, requireRole };
