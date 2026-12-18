const http = require("http");
const { WebSocketServer } = require("ws");

const PORT = Number(process.env.PORT || 8080);

// Map<roomId, { pc: WebSocket | null, mobile: WebSocket | null }>
const rooms = new Map();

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
  let joinedRoomId = null;
  let joinedRole = null;

  ws.on("message", (raw) => {
    const text = raw.toString("utf8");
    let msg;
    try {
      msg = JSON.parse(text);
    } catch {
      return;
    }

    if (msg.type === "relay_join" && typeof msg.roomId === "string" && (msg.role === "pc" || msg.role === "mobile")) {
      joinedRoomId = msg.roomId.slice(0, 64);
      joinedRole = msg.role;
      if (!rooms.has(joinedRoomId)) {
        rooms.set(joinedRoomId, { pc: null, mobile: null });
      }
      const room = rooms.get(joinedRoomId);
      if (room[joinedRole] && room[joinedRole] !== ws && room[joinedRole].readyState === 1) {
        room[joinedRole].close(1000, "Replaced by newer connection");
      }
      room[joinedRole] = ws;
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
      ws.send(JSON.stringify({ v: 1, type: "relay_peer_offline" }));
    }
  });

  ws.on("close", () => {
    if (!joinedRoomId || !joinedRole) return;
    const room = rooms.get(joinedRoomId);
    if (room && room[joinedRole] === ws) {
      room[joinedRole] = null;
      if (!room.pc && !room.mobile) {
        rooms.delete(joinedRoomId);
      }
    }
  });
});

server.listen(PORT, () => {
  console.log(`NEXVORA Relay listening on port ${PORT} (WebSocket path /ws)`);
});
