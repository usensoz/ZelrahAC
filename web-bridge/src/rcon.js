import net from 'node:net';

const AUTH = 3;
const COMMAND = 2;

function packet(id, type, body) {
  const payload = Buffer.from(body, 'utf8');
  const output = Buffer.allocUnsafe(payload.length + 14);
  output.writeInt32LE(payload.length + 10, 0);
  output.writeInt32LE(id, 4);
  output.writeInt32LE(type, 8);
  payload.copy(output, 12);
  output.writeInt16LE(0, 12 + payload.length);
  return output;
}

export class RconClient {
  constructor({ host, port, password, timeoutMs = 4000 }) {
    this.host = host;
    this.port = port;
    this.password = password;
    this.timeoutMs = timeoutMs;
  }

  execute(command) {
    return new Promise((resolve, reject) => {
      const socket = net.createConnection({ host: this.host, port: this.port });
      let buffer = Buffer.alloc(0);
      let authenticated = false;
      let response = '';
      let idle;
      const timeout = setTimeout(() => finish(new Error('RCON timeout')), this.timeoutMs);

      const finish = (error) => {
        clearTimeout(timeout);
        clearTimeout(idle);
        socket.destroy();
        if (error) reject(error); else resolve(response.trim());
      };

      socket.once('error', finish);
      socket.once('connect', () => socket.write(packet(1, AUTH, this.password)));
      socket.on('data', chunk => {
        buffer = Buffer.concat([buffer, chunk]);
        while (buffer.length >= 4) {
          const length = buffer.readInt32LE(0);
          if (length < 10 || length > 4 * 1024 * 1024) return finish(new Error('Invalid RCON packet'));
          if (buffer.length < length + 4) break;
          const frame = buffer.subarray(0, length + 4);
          buffer = buffer.subarray(length + 4);
          const id = frame.readInt32LE(4);
          const body = frame.subarray(12, frame.length - 2).toString('utf8');
          if (!authenticated) {
            if (id === -1) return finish(new Error('RCON authentication failed'));
            authenticated = true;
            socket.write(packet(2, COMMAND, command));
          } else {
            response += body;
            clearTimeout(idle);
            idle = setTimeout(() => finish(), 100);
          }
        }
      });
    });
  }
}
