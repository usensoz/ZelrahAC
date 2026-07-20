import test from 'node:test';
import assert from 'node:assert/strict';
import net from 'node:net';
import { RconClient } from '../src/rcon.js';

function reply(socket, id, type, body) {
  const text = Buffer.from(body);
  const packet = Buffer.alloc(text.length + 14);
  packet.writeInt32LE(text.length + 10, 0);
  packet.writeInt32LE(id, 4);
  packet.writeInt32LE(type, 8);
  text.copy(packet, 12);
  socket.write(packet);
}

test('authenticates and executes an RCON command', async () => {
  const server = net.createServer(socket => {
    let calls = 0;
    socket.on('data', data => {
      calls++;
      if (calls === 1) reply(socket, data.readInt32LE(4), 2, '');
      else reply(socket, data.readInt32LE(4), 0, 'ZELRAH_JSON {"ok":true}');
    });
  });
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  try {
    const address = server.address();
    const client = new RconClient({ host: '127.0.0.1', port: address.port, password: 'secret' });
    assert.equal(await client.execute('zelrahac rcon status'), 'ZELRAH_JSON {"ok":true}');
  } finally {
    server.close();
  }
});
