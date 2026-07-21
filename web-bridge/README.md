# ZelrahAC RCON bridge

This backend keeps the Minecraft RCON password off the browser. It exposes only server status, player inspection,
temporary ban/mute, and revocation operations; arbitrary console commands are deliberately unavailable.

1. In `server.properties`, set `enable-rcon=true`, keep `rcon.port=25575`, and use a long random `rcon.password`.
2. Firewall port 25575 so only the bridge host can reach it. Never expose RCON publicly.
3. Copy `.env.example` to your process manager's secret environment and replace every secret.
4. Start with `node --env-file=.env src/server.js` from this directory.
5. Reverse-proxy port 8787 behind HTTPS. Keep `BRIDGE_HOST=127.0.0.1` when the website runs on the same machine.

The frontend must call its own authenticated site backend. Do not embed `BRIDGE_API_KEY` in public JavaScript;
the site backend should attach `Authorization: Bearer ...` while proxying requests to this bridge.

Endpoints:

- `GET /health`
- `GET /api/server/status`
- `GET /api/player/:name`
- `GET /api/database/stats`
- `POST /api/database/cleanup`
- `POST /api/moderation/apply` with `{ "type":"ban|mute", "player":"Name", "duration":"1h", "reason":"..." }`
- `POST /api/moderation/revoke` with `{ "type":"ban|mute", "player":"Name" }`
