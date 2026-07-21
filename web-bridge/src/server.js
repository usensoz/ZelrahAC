import http from 'node:http';
import crypto from 'node:crypto';
import { RconClient } from './rcon.js';

const required = name => {
  const value = process.env[name];
  if (!value) throw new Error(`Missing environment variable ${name}`);
  return value;
};

const config = {
  host: process.env.BRIDGE_HOST ?? '127.0.0.1',
  port: Number(process.env.BRIDGE_PORT ?? 8787),
  apiKey: required('BRIDGE_API_KEY'),
  origin: required('ALLOWED_ORIGIN'),
  rcon: {
    host: process.env.RCON_HOST ?? '127.0.0.1',
    port: Number(process.env.RCON_PORT ?? 25575),
    password: required('RCON_PASSWORD')
  }
};

if (config.apiKey.length < 32 || config.rcon.password.length < 20) {
  throw new Error('BRIDGE_API_KEY must be at least 32 and RCON_PASSWORD at least 20 characters');
}

const rcon = new RconClient(config.rcon);
const requests = new Map();
const NAME = /^[A-Za-z0-9_]{3,16}$/;
const DURATION = /^(?:[1-9]\d{0,3})(?:s|m|h|d)$/i;

function secureEqual(actual, expected) {
  const a = Buffer.from(actual);
  const b = Buffer.from(expected);
  return a.length === b.length && crypto.timingSafeEqual(a, b);
}

function authorized(request) {
  const header = request.headers.authorization ?? '';
  return header.startsWith('Bearer ') && secureEqual(header.slice(7), config.apiKey);
}

function rateAllowed(ip) {
  const now = Date.now();
  const state = requests.get(ip);
  if (!state || now - state.started >= 60_000) {
    requests.set(ip, { started: now, count: 1 });
    return true;
  }
  return ++state.count <= 60;
}

function send(response, status, payload) {
  response.writeHead(status, {
    'content-type': 'application/json; charset=utf-8',
    'cache-control': 'no-store',
    'access-control-allow-origin': config.origin,
    'vary': 'origin'
  });
  response.end(JSON.stringify(payload));
}

async function body(request) {
  let raw = '';
  for await (const chunk of request) {
    raw += chunk;
    if (raw.length > 16_384) throw new Error('BODY_TOO_LARGE');
  }
  try { return JSON.parse(raw || '{}'); }
  catch { throw new Error('INVALID_JSON'); }
}

function cleanReason(value) {
  if (typeof value !== 'string') return null;
  const reason = value.trim();
  if (reason.length < 2 || reason.length > 160 || /[\r\n§]/.test(reason)) return null;
  return reason;
}

function result(raw) {
  const marker = 'ZELRAH_JSON ';
  const at = raw.lastIndexOf(marker);
  if (at < 0) return { ok: true, output: raw };
  try { return JSON.parse(raw.slice(at + marker.length).trim()); }
  catch { return { ok: false, error: 'INVALID_PLUGIN_RESPONSE' }; }
}

const server = http.createServer(async (request, response) => {
  if (request.method === 'OPTIONS') {
    response.writeHead(204, {
      'access-control-allow-origin': config.origin,
      'access-control-allow-methods': 'GET,POST,OPTIONS',
      'access-control-allow-headers': 'authorization,content-type',
      'access-control-max-age': '600'
    });
    return response.end();
  }
  if (!rateAllowed(request.socket.remoteAddress ?? 'unknown')) return send(response, 429, { ok: false, error: 'RATE_LIMIT' });
  if (request.url === '/health' && request.method === 'GET') return send(response, 200, { ok: true });
  if (!authorized(request)) return send(response, 401, { ok: false, error: 'UNAUTHORIZED' });

  try {
    if (request.url === '/api/server/status' && request.method === 'GET') {
      return send(response, 200, result(await rcon.execute('zelrahac rcon status')));
    }
    if (request.url === '/api/database/stats' && request.method === 'GET') {
      return send(response, 200, result(await rcon.execute('zelrahac rcon dbstats')));
    }
    if (request.url === '/api/database/cleanup' && request.method === 'POST') {
      return send(response, 202, result(await rcon.execute('zelrahac rcon dbcleanup')));
    }
    if (request.url?.startsWith('/api/player/') && request.method === 'GET') {
      const name = decodeURIComponent(request.url.slice('/api/player/'.length));
      if (!NAME.test(name)) return send(response, 400, { ok: false, error: 'INVALID_PLAYER' });
      return send(response, 200, result(await rcon.execute(`zelrahac rcon player ${name}`)));
    }
    if (request.url === '/api/moderation/apply' && request.method === 'POST') {
      const data = await body(request);
      const type = String(data.type ?? '').toLowerCase();
      const name = String(data.player ?? '');
      const duration = String(data.duration ?? '');
      const reason = cleanReason(data.reason);
      if (!['ban', 'mute'].includes(type) || !NAME.test(name) || !DURATION.test(duration) || !reason) {
        return send(response, 400, { ok: false, error: 'INVALID_INPUT' });
      }
      const output = await rcon.execute(`zelrahac temp${type} ${name} ${duration} ${reason}`);
      return send(response, 200, { ok: true, output });
    }
    if (request.url === '/api/moderation/revoke' && request.method === 'POST') {
      const data = await body(request);
      const type = String(data.type ?? '').toLowerCase();
      const name = String(data.player ?? '');
      if (!['ban', 'mute'].includes(type) || !NAME.test(name)) return send(response, 400, { ok: false, error: 'INVALID_INPUT' });
      const output = await rcon.execute(`zelrahac un${type} ${name}`);
      return send(response, 200, { ok: true, output });
    }
    return send(response, 404, { ok: false, error: 'NOT_FOUND' });
  } catch (error) {
    const publicError = ['BODY_TOO_LARGE', 'INVALID_JSON'].includes(error.message) ? error.message : 'RCON_UNAVAILABLE';
    return send(response, publicError === 'RCON_UNAVAILABLE' ? 503 : 400, { ok: false, error: publicError });
  }
});

server.requestTimeout = 7_000;
server.headersTimeout = 8_000;
server.listen(config.port, config.host, () => {
  console.log(`ZelrahAC RCON bridge listening on http://${config.host}:${config.port}`);
});
