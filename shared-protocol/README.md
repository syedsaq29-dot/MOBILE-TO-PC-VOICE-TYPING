# Phone2PC Shared Wire Protocol (v1)

Both the Android application (`com.example.data.protocol`) and the Windows desktop application (`Phone2PC.Core.Protocol`) implement this exact protocol.

## 1. QR Pairing Payload
Windows generates a UTF-8 JSON QR code:
```json
{
  "v": 1,
  "pcId": "pc-unique-uuid",
  "pcName": "WORKSTATION-PC",
  "lanUrls": ["ws://192.168.1.42:49215/ws"],
  "relayUrl": "wss://your-relay.example.com/ws",
  "roomId": "room-unique-id",
  "token": "32-char-secret-auth-token",
  "encKey": "base64-encoded-32-byte-aes-256-key"
}
```

## 2. Authentication & Relay Handshake
1. If connecting via Internet Relay, the client sends:
   ```json
   { "v": 1, "type": "relay_join", "roomId": "<roomId>", "role": "mobile" }
   ```
   (Windows sends `"role": "pc"`).
2. Mobile authenticates with the PC:
   ```json
   { "v": 1, "type": "auth", "deviceId": "<uuid>", "deviceName": "Pixel 8", "token": "<token>" }
   ```
3. PC verifies `token` in constant time and replies with `{ "v": 1, "type": "auth_ok" }` or `{ "v": 1, "type": "auth_err", "reason": "..." }` and closes unauthenticated sockets.

## 3. End-to-End Encrypted Envelope
All operational messages are encrypted with **AES-256-GCM** (12-byte random nonce, 16-byte authentication tag appended to ciphertext):
```json
{
  "v": 1,
  "type": "enc",
  "nonce": "<base64-12-bytes>",
  "ciphertext": "<base64-ciphertext-plus-16-byte-tag>"
}
```

## 4. Inner Message Schema
Decrypted JSON inside `ciphertext`:
- `id`: UUID string (deduplication key)
- `seq`: monotonically increasing integer (deduplication + ordering)
- `msgType`: `"ping"` | `"pong"` | `"text_commit"` | `"live_diff"` | `"key_command"` | `"doc_chunk"` | `"ack"` | `"pc_status"`
- `text`: UTF-8 text payload
- `source`: `"keyboard"` | `"voice"` | `"ocr"` | `"clipboard"`
- `appendNewline`: boolean
- `useClipboardPaste`: boolean (uses PC clipboard + Ctrl+V for fast large document insertion)
- `backspaceCount`, `insertText`: for `live_diff`
- `key`, `repeat`: for `key_command` (`ENTER`, `BACKSPACE`, `TAB`, `SPACE`, `SELECT_ALL`, `CLEAR_ALL`, `UNDO`, `COPY`, `PASTE`)
- `transferId`, `chunkIndex`, `totalChunks`: for reliable multi-chunk `doc_chunk` transfers
