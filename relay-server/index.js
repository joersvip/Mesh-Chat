const WebSocket = require('ws');

const PORT = process.env.PORT || 8080;
const wss = new WebSocket.Server({ port: PORT });

console.log(`=================================================`);
console.log(`   MESH COMMUNICATION RELAY SERVER IS RUNNING    `);
console.log(`   Listening on port: ${PORT}                    `);
console.log(`=================================================`);

// Track connected clients
const clients = new Set();

wss.on('connection', (ws, req) => {
    const ip = req.socket.remoteAddress;
    clients.add(ws);
    console.log(`[+ CONNECTED] New client connected from ${ip}. Total clients: ${clients.size}`);

    // Track state of client for logging
    let clientUuid = 'Unknown';
    let clientName = 'Unknown';

    ws.on('message', (message) => {
        try {
            const dataStr = message.toString();
            const parts = dataStr.split('|');

            if (parts.length > 0) {
                const messageType = parts[0];
                if (messageType === 'MESH_DISCOVER') {
                    // MESH_DISCOVER|uuid|displayName|avatarId|status
                    clientUuid = parts[1] || clientUuid;
                    clientName = parts[2] || clientName;
                    console.log(`[🔍 DISCOVERY] Peer "${clientName}" (${clientUuid}) advertised profile. Relay forwarding to ${clients.size - 1} other peer(s).`);
                } else if (messageType === 'MESH_CHAT') {
                    // MESH_CHAT|id|senderUuid|senderDisplayName|senderAvatarId|recipientUuid|text|timestamp|isGroup
                    const senderName = parts[3];
                    const recipientUuid = parts[5];
                    const text = parts[6];
                    const isGroup = parts[8] === 'true';
                    console.log(`[💬 CHAT] "${senderName}" -> ${isGroup ? 'Group' : recipientUuid}: "${text}". Relay forwarding to ${clients.size - 1} other peer(s).`);
                } else {
                    console.log(`[📦 PACKET] Received: "${dataStr.substring(0, 100)}"`);
                }
            }

            // Relay the message to all other connected clients
            for (const client of clients) {
                if (client !== ws && client.readyState === WebSocket.OPEN) {
                    client.send(dataStr);
                }
            }
        } catch (err) {
            console.error(`[❌ ERROR] Failed to process message:`, err.message);
        }
    });

    ws.on('close', (code, reason) => {
        clients.delete(ws);
        console.log(`[- DISCONNECTED] Client "${clientName}" (${clientUuid}) disconnected. Total clients: ${clients.size}`);
    });

    ws.on('error', (err) => {
        console.error(`[💥 ERROR] Client connection error:`, err.message);
        clients.delete(ws);
    });
});
