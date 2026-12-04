class HttpError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

// Même format d'erreur que les services Spring : {"error": "..."}
function notFound(req, res) {
  res.status(404).json({ error: 'Route not found' });
}

// Express reconnaît un gestionnaire d'erreurs à ses 4 paramètres : gardez-les.
function errorHandler(err, req, res, next) {
  const status = err.status || (err.type === 'entity.parse.failed' ? 400 : 500);
  if (status === 500) console.error(err);
  res.status(status).json({
    error: status === 500 ? 'Internal server error' : (err.type === 'entity.parse.failed' ? 'Invalid JSON body' : err.message),
  });
}

module.exports = { HttpError, errorHandler, notFound };
