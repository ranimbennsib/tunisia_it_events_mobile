const config = require('./config');

// Client Eureka minimal (protocole REST d'Eureka) : enregistrement, heartbeat,
// désinscription et recherche d'instances d'un autre service.
let instanceId = null;
let heartbeat = null;
const cache = new Map();   // appName -> { at, instances }
const rr = new Map();      // appName -> compteur round-robin
const CACHE_MS = 15000;

const headers = { 'Content-Type': 'application/json', Accept: 'application/json' };

function instanceBody() {
  const { instanceHost, instanceIp, appName } = config.eureka;
  const base = `http://${instanceHost}:${config.port}`;
  return {
    instance: {
      instanceId,
      hostName: instanceHost,
      app: appName,
      ipAddr: instanceIp,
      vipAddress: appName.toLowerCase(),
      secureVipAddress: appName.toLowerCase(),
      status: 'UP',
      port: { $: config.port, '@enabled': 'true' },
      securePort: { $: 443, '@enabled': 'false' },
      homePageUrl: `${base}/`,
      statusPageUrl: `${base}/actuator/health`,
      healthCheckUrl: `${base}/actuator/health`,
      dataCenterInfo: { '@class': 'com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo', name: 'MyOwn' },
      metadata: { framework: 'express' },
    },
  };
}

async function register() {
  const res = await fetch(`${config.eureka.url}/apps/${config.eureka.appName}`, {
    method: 'POST', headers, body: JSON.stringify(instanceBody()), signal: AbortSignal.timeout(5000),
  });
  if (!res.ok) throw new Error(`Eureka register HTTP ${res.status}`);
}

async function start() {
  if (!config.eureka.enabled) return;
  instanceId = `${config.eureka.instanceHost}:${config.eureka.appName.toLowerCase()}:${config.port}`;

  const tryRegister = async () => {
    try {
      await register();
      console.log(`Eureka: ${config.eureka.appName} enregistré (${instanceId})`);
      return true;
    } catch (err) {
      console.warn(`Eureka indisponible : ${err.message}`);
      return false;
    }
  };
  await tryRegister();

  // Heartbeat toutes les 30 s ; si Eureka a oublié l'instance (404) ou était arrêté, on se réenregistre.
  heartbeat = setInterval(async () => {
    try {
      const res = await fetch(
        `${config.eureka.url}/apps/${config.eureka.appName}/${instanceId}?status=UP`,
        { method: 'PUT', signal: AbortSignal.timeout(5000) });
      if (res.status === 404) await tryRegister();
    } catch (err) {
      console.warn(`Eureka heartbeat échoué : ${err.message}`);
    }
  }, 30000);
  heartbeat.unref();
}

async function stop() {
  if (heartbeat) clearInterval(heartbeat);
  if (!config.eureka.enabled || !instanceId) return;
  try {
    await fetch(`${config.eureka.url}/apps/${config.eureka.appName}/${instanceId}`, {
      method: 'DELETE', signal: AbortSignal.timeout(3000),
    });
    console.log('Eureka: instance désinscrite');
  } catch { /* arrêt : on ignore */ }
}

// Retourne l'adresse d'une instance UP du service (round-robin), ou null.
async function resolve(appName) {
  if (!config.eureka.enabled) return null;
  const key = appName.toUpperCase();

  let entry = cache.get(key);
  if (!entry || Date.now() - entry.at > CACHE_MS) {
    try {
      const res = await fetch(`${config.eureka.url}/apps/${key}`, { headers: { Accept: 'application/json' }, signal: AbortSignal.timeout(3000) });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const body = await res.json();
      const list = [].concat(body.application?.instance || []).filter((i) => i.status === 'UP');
      entry = { at: Date.now(), instances: list };
      cache.set(key, entry);
    } catch {
      return null;
    }
  }
  if (entry.instances.length === 0) return null;

  const n = (rr.get(key) || 0) % entry.instances.length;
  rr.set(key, n + 1);
  const i = entry.instances[n];
  return `http://${i.ipAddr || i.hostName}:${i.port?.$}`;
}

module.exports = { start, stop, resolve };
