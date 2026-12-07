// Traces OpenTelemetry vers Tempo. Désactivé par défaut : OTEL_ENABLED=true pour l'activer.
// Doit être chargé AVANT express (première ligne de server.js).
if (String(process.env.OTEL_ENABLED).toLowerCase() === 'true') {
  try {
    const { NodeSDK } = require('@opentelemetry/sdk-node');
    const { OTLPTraceExporter } = require('@opentelemetry/exporter-trace-otlp-http');
    const { HttpInstrumentation } = require('@opentelemetry/instrumentation-http');
    const { ExpressInstrumentation } = require('@opentelemetry/instrumentation-express');
    const { PgInstrumentation } = require('@opentelemetry/instrumentation-pg');
    const { Resource } = require('@opentelemetry/resources');

    const endpoint = process.env.OTEL_EXPORTER_OTLP_ENDPOINT || 'http://localhost:4318';
    const sdk = new NodeSDK({
      resource: new Resource({ 'service.name': 'registration-service' }),
      traceExporter: new OTLPTraceExporter({ url: `${endpoint}/v1/traces` }),
      instrumentations: [new HttpInstrumentation(), new ExpressInstrumentation(), new PgInstrumentation()],
    });
    sdk.start();
    process.on('SIGTERM', () => sdk.shutdown().catch(() => {}));
    console.log(`Tracing OpenTelemetry actif -> ${endpoint}`);
  } catch (err) {
    console.warn(`Tracing désactivé : ${err.message}`);
  }
}
