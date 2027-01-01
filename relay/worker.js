// Passes messages, calls and "is holding a phone" between players who share a key.
import { DurableObject } from "cloudflare:workers";

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;
const TYPES = new Set(["msg", "call", "accept", "hangup", "state"]);

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.headers.get("Upgrade") !== "websocket") return new Response("Block Phone relay is running.");
    if (!env.KEY || url.searchParams.get("key") !== env.KEY) return new Response("Wrong key", { status: 403 });
    const room = (url.searchParams.get("room") || "").slice(0, 80);
    if (!room) return new Response("No room", { status: 400 });
    return env.ROOMS.get(env.ROOMS.idFromName(room)).fetch(request);
  },
};

export class Room extends DurableObject {
  async fetch(request) {
    const url = new URL(request.url);
    const id = url.searchParams.get("id") || "";
    const name = (url.searchParams.get("name") || "").slice(0, 16);
    if (!UUID.test(id) || !name) return new Response("Bad player", { status: 400 });
    if (this.ctx.getWebSockets().length >= 64) return new Response("Room full", { status: 503 });
    for (const old of this.ctx.getWebSockets(id)) old.close(4000, "Connected again");
    const pair = new WebSocketPair();
    this.ctx.acceptWebSocket(pair[1], [id]);
    pair[1].serializeAttachment({ id, name });
    this.sendPeers();
    return new Response(null, { status: 101, webSocket: pair[0] });
  }

  webSocketMessage(socket, data) {
    const me = socket.deserializeAttachment();
    if (typeof data !== "string") {
      // Voice: 36 characters naming the listener, then sound. Send it on with the speaker's name instead.
      if (data.byteLength <= 36 || data.byteLength > 4096) return;
      const to = new TextDecoder().decode(data.slice(0, 36));
      const out = new Uint8Array(data.slice(0));
      out.set(new TextEncoder().encode(me.id));
      for (const peer of this.ctx.getWebSockets(to)) peer.send(out);
      return;
    }
    if (data.length > 2000) return;
    let message;
    try { message = JSON.parse(data); } catch { return; }
    if (!message || !TYPES.has(message.t)) return;
    message.from = me.id;
    message.name = me.name;
    const text = JSON.stringify(message);
    const targets = message.t === "state" && !message.to ? this.ctx.getWebSockets() : this.ctx.getWebSockets(String(message.to));
    for (const peer of targets) if (peer !== socket) peer.send(text);
  }

  webSocketClose(socket) { this.sendPeers(socket); }
  webSocketError(socket) { this.sendPeers(socket); }

  sendPeers(leaving) {
    const sockets = this.ctx.getWebSockets().filter((s) => s !== leaving && s.readyState === 1);
    const peers = sockets.map((s) => s.deserializeAttachment());
    const text = JSON.stringify({ t: "peers", peers });
    for (const s of sockets) s.send(text);
  }
}
