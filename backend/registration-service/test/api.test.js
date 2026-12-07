// Tests d'intégration : vraie base PostgreSQL + faux Keycloak / Event Service / Account Service / Eureka / Config Service.
// Lancer avec : TEST_DB_PORT=5440 npm test   (ignoré si TEST_DB_PORT n'est pas défini)
const test = require('node:test');
const assert = require('node:assert');
const http = require('node:http');
const { generateKeyPair, exportJWK, SignJWT } = require('jose');

const DB_PORT = process.env.TEST_DB_PORT;
const skip = !DB_PORT && 'TEST_DB_PORT non défini';

function startServer(handler) {
  return new Promise((resolve) => {
    const server = http.createServer(handler);
    server.listen(0, '127.0.0.1', () => resolve({ server, url: `http://127.0.0.1:${server.address().port}` }));
  });
}
const json = (res, status, body) => { res.writeHead(status, { 'Content-Type': 'application/json' }); res.end(JSON.stringify(body)); };

test('registration-service', { skip }, async (t) => {
  const ISSUER = 'http://keycloak.test/realms/tunisia-events';
  const { publicKey, privateKey } = await generateKeyPair('RS256');
  const jwk = { ...(await exportJWK(publicKey)), kid: 'k1', alg: 'RS256', use: 'sig' };
  const token = (sub, roles, extra = {}) => new SignJWT({ realm_access: { roles }, email: `${sub}@t.tn`, given_name: sub, family_name: 'Test', ...extra })
    .setProtectedHeader({ alg: 'RS256', kid: 'k1' }).setSubject(sub).setIssuer(ISSUER).setExpirationTime('10m').sign(privateKey);

  const future = new Date(Date.now() + 86400000).toISOString();
  const events = {
    4: { id: 4, title: 'DevFest', status: 'APPROVED', startDate: future, capacity: 2, organizerId: 8, city: 'Tunis' },
    5: { id: 5, title: 'Passé', status: 'APPROVED', startDate: new Date(Date.now() - 86400000).toISOString(), capacity: 10, organizerId: 8 },
    6: { id: 6, title: 'En attente', status: 'PENDING', startDate: future, capacity: 10, organizerId: 8 },
  };
  const jwksSrv = await startServer((req, res) => json(res, 200, { keys: [jwk] }));
  const eventSrv = await startServer((req, res) => {
    const m = req.url.match(/^\/api\/events\/(\d+)$/);
    return m && events[m[1]] ? json(res, 200, events[m[1]]) : json(res, 404, { error: 'nf' });
  });
  const accountSrv = await startServer((req, res) => {
    const who = (req.headers.authorization || '').slice(7);
    // l'organisateur de test a le compte n° 8, les autres le n° 99
    return json(res, 200, { id: who.includes('"org8"') || JSON.parse(Buffer.from(who.split('.')[1], 'base64url')).sub === 'org8' ? 8 : 99 });
  });
  const eurekaCalls = [];
  const eurekaSrv = await startServer((req, res) => {
    eurekaCalls.push(`${req.method} ${req.url}`);
    if (req.method === 'GET' && req.url === '/apps/EVENT-SERVICE') {
      return json(res, 200, { application: { name: 'EVENT-SERVICE', instance: [{ status: 'UP', ipAddr: '10.1.1.1', port: { $: 8083 } }] } });
    }
    res.writeHead(204); res.end();
  });
  const configSrv = await startServer((req, res) => json(res, 200, {
    name: 'registration-service',
    propertySources: [
      { source: { 'server.port': '8999', 'db.name': 'from_config' } },
      { source: { 'server.port': '1111', 'db.name': 'shared', 'db.user': 'shared_user' } },
    ],
  }));

  Object.assign(process.env, {
    DB_HOST: '127.0.0.1', DB_PORT, DB_NAME: process.env.TEST_DB_NAME || 'registration_test',
    DB_USER: process.env.TEST_DB_USER || 'postgres', DB_PASSWORD: process.env.TEST_DB_PASSWORD || 'postgres',
    KEYCLOAK_ISSUER: ISSUER, KEYCLOAK_JWKS_URI: jwksSrv.url,
    EVENT_SERVICE_URL: eventSrv.url, ACCOUNT_SERVICE_URL: accountSrv.url,
    CONFIG_SERVER_ENABLED: 'false', EUREKA_ENABLED: 'false', KAFKA_ENABLED: 'false',
  });
  const config = require('../src/config');
  await config.load();
  const { initDb, closeDb, pool } = require('../src/db');
  await initDb();
  await pool.query('TRUNCATE registrations, favorites RESTART IDENTITY');
  const app = require('../src/app');
  const appSrv = await startServer(app);

  const call = (method, path, tok, body) => fetch(appSrv.url + path, {
    method,
    headers: { ...(tok ? { Authorization: `Bearer ${tok}` } : {}), ...(body ? { 'Content-Type': 'application/json' } : {}) },
    body: body ? JSON.stringify(body) : undefined,
  });

  const u1 = await token('user1', ['USER']);
  const u2 = await token('user2', ['USER']);
  const u3 = await token('user3', ['USER']);
  const org8 = await token('org8', ['ORGANIZER']);
  const org9 = await token('org9', ['ORGANIZER']);
  const admin = await token('admin1', ['ADMIN']);
  let reg1;

  await t.test('sécurité : sans jeton 401, jeton falsifié 401, mauvais rôle 403', async () => {
    assert.equal((await call('GET', '/api/registrations/me')).status, 401);
    assert.equal((await call('GET', '/api/registrations/me', u1 + 'x')).status, 401);
    assert.equal((await call('GET', '/api/registrations/me', org8)).status, 403);
    assert.equal((await call('POST', '/api/registrations', admin, { eventId: 4 })).status, 403);
  });

  await t.test('jeton signé par une autre clé ou autre émetteur : 401', async () => {
    const other = await generateKeyPair('RS256');
    const forged = await new SignJWT({ realm_access: { roles: ['USER'] } }).setProtectedHeader({ alg: 'RS256', kid: 'k1' })
      .setSubject('x').setIssuer(ISSUER).setExpirationTime('10m').sign(other.privateKey);
    assert.equal((await call('GET', '/api/registrations/me', forged)).status, 401);
    const badIss = await new SignJWT({ realm_access: { roles: ['USER'] } }).setProtectedHeader({ alg: 'RS256', kid: 'k1' })
      .setSubject('x').setIssuer('http://evil/realms/x').setExpirationTime('10m').sign(privateKey);
    assert.equal((await call('GET', '/api/registrations/me', badIss)).status, 401);
  });

  await t.test('inscription : 201 CONFIRMED, avec nom et email du jeton', async () => {
    const res = await call('POST', '/api/registrations', u1, { eventId: 4 });
    assert.equal(res.status, 201);
    reg1 = await res.json();
    assert.equal(reg1.status, 'CONFIRMED');
    assert.equal(reg1.userId, 'user1');
    assert.equal(reg1.participantEmail, 'user1@t.tn');
    assert.equal(reg1.participantName, 'user1 Test');
  });

  await t.test('validations : doublon 409, passé 400, en attente 404, inconnu 404, corps invalide 400', async () => {
    assert.equal((await call('POST', '/api/registrations', u1, { eventId: 4 })).status, 409);
    assert.equal((await call('POST', '/api/registrations', u1, { eventId: 5 })).status, 400);
    assert.equal((await call('POST', '/api/registrations', u1, { eventId: 6 })).status, 404);
    assert.equal((await call('POST', '/api/registrations', u1, { eventId: 99 })).status, 404);
    assert.equal((await call('POST', '/api/registrations', u1, { eventId: 'abc' })).status, 400);
    const bad = await fetch(appSrv.url + '/api/registrations', { method: 'POST', headers: { Authorization: `Bearer ${u1}`, 'Content-Type': 'application/json' }, body: '{oops' });
    assert.equal(bad.status, 400);
  });

  await t.test('capacité : 2 places, la 3e personne reçoit 409 (même en parallèle)', async () => {
    const [a, b] = await Promise.all([
      call('POST', '/api/registrations', u2, { eventId: 4 }),
      call('POST', '/api/registrations', u3, { eventId: 4 }),
    ]);
    const codes = [a.status, b.status].sort();
    assert.deepEqual(codes, [201, 409]);
    const count = await (await call('GET', '/api/registrations/event/4/count')).json();
    assert.deepEqual(count, { eventId: 4, count: 2 });
  });

  await t.test('annulation : propriétaire OK, autre utilisateur 404, déjà annulée 404', async () => {
    assert.equal((await call('DELETE', `/api/registrations/${reg1.id}`, u2)).status, 404);
    const ok = await call('DELETE', `/api/registrations/${reg1.id}`, u1);
    assert.equal(ok.status, 200);
    assert.equal((await ok.json()).status, 'CANCELLED');
    assert.equal((await call('DELETE', `/api/registrations/${reg1.id}`, u1)).status, 404);
    assert.equal((await (await call('GET', '/api/registrations/event/4/count')).json()).count, 1);
  });

  await t.test('réinscription après annulation : la ligne est réactivée', async () => {
    const res = await call('POST', '/api/registrations', u1, { eventId: 4 });
    assert.equal(res.status, 201);
    assert.equal((await res.json()).id, reg1.id);
  });

  await t.test('GET /me : seulement mes inscriptions', async () => {
    const list = await (await call('GET', '/api/registrations/me', u1)).json();
    assert.equal(list.length, 1);
    assert.equal(list[0].userId, 'user1');
  });

  await t.test('liste des participants : organisateur propriétaire 200, autre organisateur 403, admin 200, participant 403', async () => {
    const mine = await call('GET', '/api/registrations/event/4', org8);
    assert.equal(mine.status, 200);
    assert.equal((await mine.json()).length, 2);
    assert.equal((await call('GET', '/api/registrations/event/4', org9)).status, 403);
    assert.equal((await call('GET', '/api/registrations/event/4', admin)).status, 200);
    assert.equal((await call('GET', '/api/registrations/event/4', u1)).status, 403);
    assert.equal((await call('GET', '/api/registrations/event/99', admin)).status, 404);
  });

  await t.test('favoris : ajout idempotent, liste, suppression', async () => {
    assert.equal((await call('POST', '/api/favorites', u1, { eventId: 4 })).status, 201);
    assert.equal((await call('POST', '/api/favorites', u1, { eventId: 4 })).status, 201);
    assert.equal((await (await call('GET', '/api/favorites', u1)).json()).length, 1);
    assert.equal((await call('POST', '/api/favorites', u1, { eventId: -1 })).status, 400);
    assert.equal((await call('DELETE', '/api/favorites/4', u1)).status, 204);
    assert.equal((await (await call('GET', '/api/favorites', u1)).json()).length, 0);
    assert.equal((await call('GET', '/api/favorites')).status, 401);
  });

  await t.test('Kafka event.cancelled : annule les inscriptions et supprime les favoris', async () => {
    await call('POST', '/api/favorites', u2, { eventId: 4 });
    const { onEventCancelled } = require('../src/messaging');
    await onEventCancelled({ eventId: 4, title: 'DevFest' });
    assert.equal((await (await call('GET', '/api/registrations/event/4/count')).json()).count, 0);
    assert.equal((await (await call('GET', '/api/favorites', u2)).json()).length, 0);
  });

  await t.test('supervision : /actuator/health et /actuator/prometheus', async () => {
    const h = await (await call('GET', '/actuator/health')).json();
    assert.equal(h.status, 'UP');
    const m = await (await call('GET', '/actuator/prometheus')).text();
    assert.match(m, /http_server_requests_seconds_count/);
    assert.match(m, /registrations_total\{action="created"\}/);
    assert.equal((await call('GET', '/inconnue')).status, 404);
  });

  await t.test('Eureka : enregistrement, heartbeat URL, résolution d\'un autre service, désinscription', async () => {
    Object.assign(config.eureka, { enabled: true, url: eurekaSrv.url });
    const eureka = require('../src/eureka');
    await eureka.start();
    assert.ok(eurekaCalls.includes('POST /apps/REGISTRATION-SERVICE'));
    assert.equal(await eureka.resolve('event-service'), 'http://10.1.1.1:8083');
    await eureka.stop();
    assert.ok(eurekaCalls.some((c) => c.startsWith('DELETE /apps/REGISTRATION-SERVICE/')));
    config.eureka.enabled = false;
  });

  await t.test('Config Service : propriétés fusionnées (la plus prioritaire gagne), variables d\'environnement prioritaires', async () => {
    const saved = { ...process.env };
    process.env.CONFIG_SERVER_ENABLED = 'true';
    process.env.CONFIG_SERVER_URL = configSrv.url;
    delete process.env.PORT; delete process.env.DB_NAME; delete process.env.DB_USER;
    await config.load();
    assert.equal(config.port, 8999);
    assert.equal(config.db.database, 'from_config');
    assert.equal(config.db.user, 'shared_user');
    process.env.PORT = '7777';
    await config.load();
    assert.equal(config.port, 7777);
    Object.assign(process.env, saved);
  });

  appSrv.server.close();
  for (const s of [jwksSrv, eventSrv, accountSrv, eurekaSrv, configSrv]) s.server.close();
  await closeDb();
});
