const express = require('express');
const { pool } = require('./db');
const { authenticate, requireRole } = require('./auth');
const { HttpError } = require('./errors');
const { getEvent } = require('./eventClient');
const { getMyAccountId } = require('./accountClient');
const { publish, TOPICS } = require('./messaging');
const { registrationsTotal } = require('./metrics');

const router = express.Router();

function toDto(r) {
  return {
    id: r.id,
    eventId: Number(r.event_id),
    userId: r.user_id,
    participantName: r.participant_name,
    participantEmail: r.participant_email,
    status: r.status,
    createdAt: r.created_at,
  };
}

function toEventId(value) {
  const id = Number(value);
  if (!Number.isInteger(id) || id <= 0) throw new HttpError(400, 'Invalid event id');
  return id;
}

// GET /api/registrations/me  (USER)
router.get('/me', authenticate, requireRole('USER'), async (req, res) => {
  const result = await pool.query(
    'SELECT * FROM registrations WHERE user_id = $1 ORDER BY created_at DESC',
    [req.user.id]
  );
  res.json(result.rows.map(toDto));
});

// POST /api/registrations  (USER) avec {"eventId": 4}
// Le paiement en ligne n'existe plus : l'inscription est confirmée tout de suite.
router.post('/', authenticate, requireRole('USER'), async (req, res) => {
  const eventId = req.body?.eventId;

  // 1. eventId doit être un entier positif
  if (!Number.isInteger(eventId) || eventId <= 0) {
    throw new HttpError(400, 'eventId must be a positive integer');
  }

  // 2. l'événement doit exister et être APPROVED (appel REST + circuit breaker)
  const event = await getEvent(eventId);
  if (!event || event.status !== 'APPROVED') {
    throw new HttpError(404, 'Event not found');
  }

  // 3. il ne doit pas avoir commencé
  if (new Date(event.startDate) <= new Date()) {
    throw new HttpError(400, 'Event has already started');
  }

  // 4. vérifications + écriture dans UNE transaction, verrouillée par événement :
  //    deux inscriptions simultanées ne peuvent pas dépasser la capacité.
  const client = await pool.connect();
  let saved;
  try {
    await client.query('BEGIN');
    await client.query('SELECT pg_advisory_xact_lock($1)', [eventId]);

    const existing = await client.query(
      'SELECT * FROM registrations WHERE event_id = $1 AND user_id = $2',
      [eventId, req.user.id]
    );
    const old = existing.rows[0];
    if (old && old.status !== 'CANCELLED') {
      throw new HttpError(409, 'Already registered');
    }

    const count = await client.query(
      "SELECT COUNT(*)::int AS n FROM registrations WHERE event_id = $1 AND status <> 'CANCELLED'",
      [eventId]
    );
    if (event.capacity != null && count.rows[0].n >= event.capacity) {
      throw new HttpError(409, 'Event is full');
    }

    if (old) {
      saved = await client.query(
        `UPDATE registrations SET status = 'CONFIRMED', created_at = NOW(),
           participant_name = $2, participant_email = $3 WHERE id = $1 RETURNING *`,
        [old.id, req.user.name, req.user.email]
      );
    } else {
      saved = await client.query(
        `INSERT INTO registrations (event_id, user_id, participant_name, participant_email, status)
         VALUES ($1, $2, $3, $4, 'CONFIRMED') RETURNING *`,
        [eventId, req.user.id, req.user.name, req.user.email]
      );
    }
    await client.query('COMMIT');
  } catch (err) {
    await client.query('ROLLBACK').catch(() => {});
    throw err;
  } finally {
    client.release();
  }

  const registration = toDto(saved.rows[0]);
  res.status(201).json(registration);

  // 5. message Kafka (asynchrone, ne bloque jamais la réponse)
  registrationsTotal.inc({ action: 'created' });
  publish(TOPICS.REGISTRATION_CONFIRMED, registration.id, {
    registrationId: registration.id,
    eventId,
    eventTitle: event.title,
    eventDate: event.startDate,
    city: event.city,
    userId: req.user.id,
    email: req.user.email,
    confirmedAt: new Date().toISOString(),
  });
});

// GET /api/registrations/event/:id/count  (public, appelé par l'Event Service via Feign)
router.get('/event/:id/count', async (req, res) => {
  const eventId = toEventId(req.params.id);
  const result = await pool.query(
    "SELECT COUNT(*)::int AS n FROM registrations WHERE event_id = $1 AND status <> 'CANCELLED'",
    [eventId]
  );
  res.json({ eventId, count: result.rows[0].n });
});

// GET /api/registrations/event/:id  (organisateur propriétaire ou admin)
router.get('/event/:id', authenticate, requireRole('ORGANIZER', 'ADMIN'), async (req, res) => {
  const eventId = toEventId(req.params.id);

  const event = await getEvent(eventId);
  if (!event) throw new HttpError(404, 'Event not found');

  // Un organisateur ne voit que ses événements : on compare son identifiant de compte
  // (Account Service) avec organizerId de l'événement. L'admin voit tout.
  if (!req.user.roles.includes('ADMIN')) {
    const accountId = await getMyAccountId(req.headers.authorization);
    if (Number(event.organizerId) !== accountId) throw new HttpError(403, 'Forbidden');
  }

  const result = await pool.query(
    "SELECT * FROM registrations WHERE event_id = $1 AND status <> 'CANCELLED' ORDER BY created_at DESC",
    [eventId]
  );
  res.json(result.rows.map(toDto));
});

// DELETE /api/registrations/:id  (le propriétaire)
router.delete('/:id', authenticate, requireRole('USER'), async (req, res) => {
  const id = Number(req.params.id);
  if (!Number.isInteger(id) || id <= 0) throw new HttpError(404, 'Registration not found');

  // user_id est dans le WHERE : l'inscription d'un autre ressemble à une inscription inexistante (404).
  const result = await pool.query(
    `UPDATE registrations SET status = 'CANCELLED'
     WHERE id = $1 AND user_id = $2 AND status <> 'CANCELLED' RETURNING *`,
    [id, req.user.id]
  );
  if (result.rows.length === 0) throw new HttpError(404, 'Registration not found');

  const registration = toDto(result.rows[0]);
  res.json(registration);

  registrationsTotal.inc({ action: 'cancelled' });
  publish(TOPICS.REGISTRATION_CANCELLED, registration.id, {
    registrationId: registration.id,
    eventId: registration.eventId,
    userId: req.user.id,
    email: req.user.email,
    reason: 'USER_CANCELLED',
    cancelledAt: new Date().toISOString(),
  });
});

module.exports = router;
