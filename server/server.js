const WebSocket = require('ws');
const express = require('express');
const cors = require('cors');
const { v4: uuidv4 } = require('uuid');
const http = require('http');

const app = express();
const server = http.createServer(app);
const wss = new WebSocket.Server({ server });

app.use(cors());
app.use(express.json());
app.use(express.static('public'));

// Хранение комнат и пользователей
const rooms = new Map();
const users = new Map();

// Структура данных для комнаты
class Room {
    constructor(id) {
        this.id = id;
        this.users = new Map();
        this.createdAt = new Date();
    }
    
    addUser(userId, ws, userName) {
        this.users.set(userId, {
            ws,
            userName,
            joinedAt: new Date()
        });
        
        // Уведомляем всех в комнате о новом пользователе
        this.broadcast({
            type: 'user_joined',
            userId,
            userName,
            userCount: this.users.size
        }, userId);
    }
    
    removeUser(userId) {
        this.users.delete(userId);
        
        // Уведомляем оставшихся пользователей
        this.broadcast({
            type: 'user_left',
            userId,
            userCount: this.users.size
        });
        
        // Удаляем комнату если она пуста
        if (this.users.size === 0) {
            rooms.delete(this.id);
        }
    }
    
    broadcast(message, excludeUserId = null) {
        const messageStr = JSON.stringify(message);
        this.users.forEach((user, userId) => {
            if (userId !== excludeUserId && user.ws.readyState === WebSocket.OPEN) {
                user.ws.send(messageStr);
            }
        });
    }
    
    sendToUser(userId, message) {
        const user = this.users.get(userId);
        if (user && user.ws.readyState === WebSocket.OPEN) {
            user.ws.send(JSON.stringify(message));
        }
    }
}

// WebSocket обработчик
wss.on('connection', (ws, req) => {
    const userId = uuidv4();
    users.set(userId, {
        ws,
        connectedAt: new Date(),
        room: null
    });
    
    console.log(`Новый пользователь подключился: ${userId}`);
    
    // Отправляем ID пользователя
    ws.send(JSON.stringify({
        type: 'connected',
        userId
    }));
    
    ws.on('message', (data) => {
        try {
            const message = JSON.parse(data);
            handleMessage(userId, message);
        } catch (error) {
            console.error('Ошибка обработки сообщения:', error);
        }
    });
    
    ws.on('close', () => {
        handleDisconnect(userId);
    });
    
    ws.on('error', (error) => {
        console.error('WebSocket ошибка:', error);
        handleDisconnect(userId);
    });
});

function handleMessage(userId, message) {
    const user = users.get(userId);
    if (!user) return;
    
    switch (message.type) {
        case 'create_room':
            const roomId = uuidv4().slice(0, 8);
            const room = new Room(roomId);
            rooms.set(roomId, room);
            
            user.room = roomId;
            room.addUser(userId, user.ws, message.userName || 'Пользователь');
            
            user.ws.send(JSON.stringify({
                type: 'room_created',
                roomId,
                userId
            }));
            
            console.log(`Создана комната ${roomId} пользователем ${userId}`);
            break;
            
        case 'join_room':
            const targetRoom = rooms.get(message.roomId);
            if (!targetRoom) {
                user.ws.send(JSON.stringify({
                    type: 'error',
                    message: 'Комната не найдена'
                }));
                return;
            }
            
            user.room = message.roomId;
            targetRoom.addUser(userId, user.ws, message.userName || 'Пользователь');
            
            user.ws.send(JSON.stringify({
                type: 'room_joined',
                roomId: message.roomId,
                userId,
                userCount: targetRoom.users.size
            }));
            
            console.log(`Пользователь ${userId} присоединился к комнате ${message.roomId}`);
            break;
            
        case 'leave_room':
            handleLeaveRoom(userId);
            break;
            
        case 'offer':
        case 'answer':
        case 'ice_candidate':
            // Пересылка WebRTC сигналов
            const signalingRoom = rooms.get(user.room);
            if (signalingRoom && message.targetUserId) {
                signalingRoom.sendToUser(message.targetUserId, {
                    ...message,
                    senderId: userId
                });
            }
            break;
            
        case 'toggle_audio':
        case 'toggle_video':
            // Уведомление о изменении состояния медиа
            const mediaRoom = rooms.get(user.room);
            if (mediaRoom) {
                mediaRoom.broadcast({
                    ...message,
                    userId
                }, userId);
            }
            break;
            
        default:
            console.log('Неизвестный тип сообщения:', message.type);
    }
}

function handleLeaveRoom(userId) {
    const user = users.get(userId);
    if (!user || !user.room) return;
    
    const room = rooms.get(user.room);
    if (room) {
        room.removeUser(userId);
    }
    
    user.room = null;
    console.log(`Пользователь ${userId} покинул комнату`);
}

function handleDisconnect(userId) {
    const user = users.get(userId);
    if (!user) return;
    
    if (user.room) {
        handleLeaveRoom(userId);
    }
    
    users.delete(userId);
    console.log(`Пользователь ${userId} отключился`);
}

// REST API для получения информации о комнатах
app.get('/api/rooms', (req, res) => {
    const roomList = Array.from(rooms.values()).map(room => ({
        id: room.id,
        userCount: room.users.size,
        createdAt: room.createdAt
    }));
    
    res.json(roomList);
});

app.get('/api/room/:roomId', (req, res) => {
    const room = rooms.get(req.params.roomId);
    if (!room) {
        return res.status(404).json({ error: 'Комната не найдена' });
    }
    
    res.json({
        id: room.id,
        userCount: room.users.size,
        createdAt: room.createdAt
    });
});

// Health check для .amvera.ru
app.get('/health', (req, res) => {
    res.json({ 
        status: 'ok', 
        timestamp: new Date().toISOString(),
        rooms: rooms.size,
        users: users.size
    });
});

const PORT = process.env.PORT || 3000;
server.listen(PORT, () => {
    console.log(`Сервер запущен на порту ${PORT}`);
    console.log(`WebSocket сервер готов для видеозвонков`);
});
