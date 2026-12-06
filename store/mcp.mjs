// One `bucca` profile played through its MCP server (`bucca mcp --profile <name>`), so the people and the agent of the
// store screens act while the app runs: they call the server's tools and wait on the channel notifications it sends
// for each message, join and join request (vendor/buccanet/docs/MCP.md). The process owns its profile until stop().

import { spawn } from 'node:child_process';
import { createInterface } from 'node:readline';

const PROTOCOL_VERSION = '2025-06-18';
const CHANNEL = 'notifications/claude/channel';
// Inside a Claude Code session the server writes its events to the session's inbox in place of the channel, so the
// profile's process never inherits that inbox.
const SESSION_INBOX = ['CLAUDE_CODE_MESSAGING_SOCKET', 'CLAUDE_CODE_MESSAGING_TOKEN'];

export class McpProfile {
  #server;
  #ids = 0;
  #pending = new Map();
  #listeners = new Set();

  constructor({ bucca, profile, env, log }) {
    const childEnv = Object.fromEntries(Object.entries(env).filter(([name]) => !SESSION_INBOX.includes(name)));
    this.profile = profile;
    this.#server = spawn(bucca, ['mcp', '--profile', profile], { env: childEnv, stdio: ['pipe', 'pipe', log] });
    createInterface({ input: this.#server.stdout }).on('line', (line) => this.#receive(JSON.parse(line)));
    this.#server.on('exit', (code) => this.#ended(code));
  }

  async start() {
    await this.#request('initialize', {
      protocolVersion: PROTOCOL_VERSION, capabilities: {}, clientInfo: { name: 'buccanet-store', version: '1' },
    });
    this.#write({ jsonrpc: '2.0', method: 'notifications/initialized' });
    return this;
  }

  // A tool's structured result, or an error carrying the tool's own message.
  async call(name, args = {}) {
    const result = await this.#request('tools/call', { name, arguments: args });
    if (result.isError) {
      throw new Error(`${this.profile} ${name}: ${JSON.stringify(result.structuredContent ?? result.content)}`);
    }
    return result.structuredContent ?? JSON.parse(result.content[0].text);
  }

  // The next channel notification `matches` accepts, as { content, meta }.
  next(matches) {
    return new Promise((resolve, reject) => {
      const listener = (event) => {
        if (matches(event)) {
          this.#listeners.delete(listener);
          resolve(event);
        }
      };
      listener.reject = reject;
      this.#listeners.add(listener);
    });
  }

  stop() {
    this.#server.stdin.end();
    this.#server.kill();
  }

  #request(method, params) {
    const id = ++this.#ids;
    this.#write({ jsonrpc: '2.0', id, method, params });
    return new Promise((resolve, reject) => this.#pending.set(id, { resolve, reject }));
  }

  #write(message) {
    this.#server.stdin.write(`${JSON.stringify(message)}\n`);
  }

  // A server that exits fails every call and every wait still open, so no caller waits on a process that is gone.
  #ended(code) {
    const error = new Error(`bucca mcp of ${this.profile} exited with code ${code}`);
    [...this.#pending.values(), ...this.#listeners].forEach(({ reject }) => reject(error));
    this.#pending.clear();
    this.#listeners.clear();
  }

  #receive(message) {
    if (message.method === CHANNEL) {
      [...this.#listeners].forEach((listener) => listener(message.params));
      return;
    }
    const pending = this.#pending.get(message.id);
    if (!pending) {
      return;
    }
    this.#pending.delete(message.id);
    if (message.error) {
      pending.reject(new Error(`${this.profile}: ${message.error.message}`));
    } else {
      pending.resolve(message.result);
    }
  }
}
