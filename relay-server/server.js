const http = require("http");
const { WebSocketServer } = require("ws");

const PORT = Number(process.env.PORT || 8080);
const HEARTBEAT_MS = 25000;

// Map<roomId, { pc: WebSocket | null, mobile: WebSocket | null }>
const rooms = new Map();

function safeSend(ws, payload) {
  if (ws && ws.readyState === 1) {
    try {
      ws.send(JSON.stringify(payload));
    } catch {
      // Ignore send errors on closing sockets
    }
  }
}

const server = http.createServer((req, res) => {
  if (req.url === "/health") {
    res.writeHead(200, { "Content-Type": "application/json" });
    res.end(JSON.stringify({ ok: true, rooms: rooms.size }));
    return;
  }
  res.writeHead(200, { "Content-Type": "text/plain" });
  res.end("NEXVORA Encrypted Relay Server — Connect Beyond Limits.\n");
});

const wss = new WebSocketServer({ server, path: "/ws", maxPayload: 512 * 1024 });

wss.on("connection", (ws) => {
  ws.isAlive = true;
  ws.on("pong", () => {
    ws.isAlive = true;
  });

  let joinedRoomId = null;
  let joinedRole = null;

  ws.on("message", (raw) => {
    ws.isAlive = true;
    const text = raw.toString("utf8");
    let msg;
    try {
      msg = JSON.parse(text);
    } catch {
      return;
    }

    if (
      msg.type === "relay_join" &&
      typeof msg.roomId === "string" &&
      (msg.role === "pc" || msg.role === "mobile")
    ) {
      const normalizedRoom = msg.roomId.trim().slice(0, 64);
      if (!normalizedRoom) return;

      joinedRoomId = normalizedRoom;
      joinedRole = msg.role;
      if (!rooms.has(joinedRoomId)) {
        rooms.set(joinedRoomId, { pc: null, mobile: null });
      }
      const room = rooms.get(joinedRoomId);
      if (room[joinedRole] && room[joinedRole] !== ws && room[joinedRole].readyState === 1) {
        room[joinedRole].close(1000, "Replaced by newer connection");
      }
      room[joinedRole] = ws;

      const peerRole = joinedRole === "pc" ? "mobile" : "pc";
      const peer = room[peerRole];
      if (peer && peer.readyState === 1) {
        // Notify both sides immediately so mobile resends auth if PC arrived second
        safeSend(peer, { v: 1, type: "relay_peer_online" });
        safeSend(ws, { v: 1, type: "relay_peer_online" });
      } else if (joinedRole === "mobile") {
        safeSend(ws, { v: 1, type: "relay_peer_offline" });
      }
      return;
    }

    if (!joinedRoomId || !joinedRole) return;
    const room = rooms.get(joinedRoomId);
    if (!room) return;

    const peerRole = joinedRole === "pc" ? "mobile" : "pc";
    const peer = room[peerRole];
    if (peer && peer.readyState === 1) {
      peer.send(text);
    } else if (joinedRole === "mobile" && msg.type === "auth") {
      safeSend(ws, { v: 1, type: "relay_peer_offline" });
    }
  });

  ws.on("close", () => {
    if (!joinedRoomId || !joinedRole) return;
    const room = rooms.get(joinedRoomId);
    if (room && room[joinedRole] === ws) {
      room[joinedRole] = null;
      const peerRole = joinedRole === "pc" ? "mobile" : "pc";
      const peer = room[peerRole];
      if (peer && peer.readyState === 1) {
        safeSend(peer, { v: 1, type: "relay_peer_offline" });
      }
      if (!room.pc && !room.mobile) {
        rooms.delete(joinedRoomId);
      }
    }
  });
});

// Keep NAT/cloud proxy idle connections alive across mobile data and PC Ethernet
const heartbeat = setInterval(() => {
  wss.clients.forEach((ws) => {
    if (ws.isAlive === false) {
      return ws.terminate();
    }
    ws.isAlive = false;
    try {
      ws.ping();
    } catch {
      ws.terminate();
    }
  });
}, HEARTBEAT_MS);

wss.on("close", () => {
  clearInterval(heartbeat);
});

function shutdown() {
  clearInterval(heartbeat);
  wss.close(() => {
    server.close(() => process.exit(0));
  });
}

process.on("SIGTERM", shutdown);
process.on("SIGINT", shutdown);

server.listen(PORT, () => {
  console.log(`NEXVORA Relay listening on port ${PORT} (WebSocket path /ws)`);
});
