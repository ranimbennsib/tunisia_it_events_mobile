const { Kafka, logLevel } = require('kafkajs');
const config = require('./config');
const { pool } = require('./db');
const { registrationsTotal } = require('./metrics');

const TOPICS = {
  // produits par ce service
  REGISTRATION_CONFIRMED: 'registration.confirmed',
  REGISTRATION_CANCELLED: 'registration.cancelled',
  // produits par l'Event Service, consommés ici
  EVENT_UPDATED: 'event.updated',
  EVENT_CANCELLED: 'event.cancelled',
};

let producer = null;
let consumer = null;
let stopped = false;
let retryTimer = null;

// Publie un message JSON. Une panne de Kafka ne doit jamais faire échouer l'inscription.
async function publish(topic, key, value) {
  if (!producer) {
    console.warn(`Kafka non connecté : message ${topic} non publié`);
    return false;
  }
  try {
    await producer.send({ topic, messages: [{ key: String(key), value: JSON.stringify(value) }] });
    return true;
  } catch (err) {
    console.warn(`Message ${topic} non publié : ${err.message}`);
    return false;
  }
}

// L'événement a été supprimé : on annule toutes ses inscriptions et ses favoris.
async function onEventCancelled(msg) {
  const eventId = Number(msg.eventId);
  if (!Number.isInteger(eventId)) return;

  const result = await pool.query(
    `UPDATE registrations SET status = 'CANCELLED'
     WHERE event_id = $1 AND status <> 'CANCELLED' RETURNING id, user_id, participant_email`,
    [eventId]
  );
  await pool.query('DELETE FROM favorites WHERE event_id = $1', [eventId]);

  console.log(`event.cancelled ${eventId} : ${result.rowCount} inscription(s) annulée(s)`);
  for (const row of result.rows) {
    registrationsTotal.inc({ action: 'event_cancelled' });
    await publish(TOPICS.REGISTRATION_CANCELLED, row.id, {
      registrationId: row.id, eventId, userId: row.user_id, email: row.participant_email,
      eventTitle: msg.title || null, reason: 'EVENT_CANCELLED', cancelledAt: new Date().toISOString(),
    });
  }
}

// L'événement a été modifié (et repasse en validation) : on le journalise seulement.
async function onEventUpdated(msg) {
  console.log(`event.updated ${msg.eventId} : "${msg.title}" modifié, les inscriptions sont conservées`);
}

async function connect() {
  const kafka = new Kafka({
    clientId: 'registration-service',
    brokers: config.kafka.brokers,
    logLevel: logLevel.NOTHING,
    retry: { retries: 2, initialRetryTime: 500 },
  });

  // crée les topics s'ils n'existent pas encore
  const admin = kafka.admin();
  await admin.connect();
  await admin.createTopics({
    waitForLeaders: true,
    topics: Object.values(TOPICS).map((topic) => ({ topic, numPartitions: 1, replicationFactor: 1 })),
  });
  await admin.disconnect();

  producer = kafka.producer();
  await producer.connect();

  consumer = kafka.consumer({ groupId: config.kafka.groupId });
  await consumer.connect();
  await consumer.subscribe({ topics: [TOPICS.EVENT_CANCELLED, TOPICS.EVENT_UPDATED], fromBeginning: false });
  await consumer.run({
    eachMessage: async ({ topic, message }) => {
      try {
        const msg = JSON.parse(message.value.toString());
        if (topic === TOPICS.EVENT_CANCELLED) await onEventCancelled(msg);
        else if (topic === TOPICS.EVENT_UPDATED) await onEventUpdated(msg);
      } catch (err) {
        console.error(`Message ${topic} ignoré : ${err.message}`);
      }
    },
  });
  console.log(`Kafka connecté (${config.kafka.brokers.join(',')}) : écoute de ${TOPICS.EVENT_CANCELLED}, ${TOPICS.EVENT_UPDATED}`);
}

// Le service démarre même si Kafka est arrêté : on réessaie toutes les 10 s en arrière-plan.
async function start() {
  if (!config.kafka.enabled) return;
  const attempt = async () => {
    if (stopped) return;
    try {
      await connect();
    } catch (err) {
      console.warn(`Kafka indisponible (${err.message}) : nouvel essai dans 10 s`);
      await cleanup();
      retryTimer = setTimeout(attempt, 10000);
      retryTimer.unref();
    }
  };
  attempt();
}

async function cleanup() {
  const p = producer, c = consumer;
  producer = null;
  consumer = null;
  try { if (c) await c.disconnect(); } catch { /* ignoré */ }
  try { if (p) await p.disconnect(); } catch { /* ignoré */ }
}

async function stop() {
  stopped = true;
  if (retryTimer) clearTimeout(retryTimer);
  await cleanup();
}

module.exports = { start, stop, publish, TOPICS, onEventCancelled };
