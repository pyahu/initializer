import { registerOTel } from '@vercel/otel';

// Spans for rendering, routes and fetch, sent over OTLP when OTEL_EXPORTER_OTLP_ENDPOINT is set. The calls to the
// service carry traceparent, so a click and the service's work are one trace (Next.js guide, step 8)[[#grpc]]: the
// gRPC client adds it to each call itself[[/grpc]].
[[^webAuth]]
export function register() {
[[/webAuth]]
[[#webAuth]]
[[^pyahu]]
export function register() {
[[/pyahu]]
[[#pyahu]]
export async function register() {
[[/pyahu]]
[[/webAuth]]
  registerOTel({
    serviceName: '[[name]]-web',
[[^grpc]]
    instrumentationConfig: {
      fetch: { propagateContextUrls: [process.env.API_BASE_URL ?? 'http://localhost:8080'] },
    },
[[/grpc]]
  });
[[#webAuth]]
[[#pyahu]]
  // On the laptop ZITADEL answers over HTTPS with a certificate of the local CA. pyahu up names a bundle of that CA
  // and the public roots in SSL_CERT_FILE (local development guide, step 5). Never set in production.
  if (process.env.NEXT_RUNTIME === 'nodejs' && process.env.NODE_ENV === 'development' && process.env.SSL_CERT_FILE) {
    const { readFileSync } = await import('node:fs');
    const { setDefaultCACertificates } = await import('node:tls');
    const pem = readFileSync(process.env.SSL_CERT_FILE, 'utf8');
    setDefaultCACertificates(pem.match(/-----BEGIN CERTIFICATE-----[\s\S]+?-----END CERTIFICATE-----/g) ?? []);
  }
[[/pyahu]]
[[/webAuth]]
}
