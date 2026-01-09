package com.itranswarp.learnjava;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * NIO聊天服务器端实现
 * 使用非阻塞I/O和选择器管理多个客户端连接
 * 核心技术：ServerSocketChannel(服务器通道) + Selector(选择器) + ConcurrentHashMap(并发集合)
 */
public class Server {
    // 服务器监听端口
    private static final int PORT = 3023;
    // 缓冲区大小（字节）
    private static final int BUFFER_SIZE = 1024;
    
    // 存储所有客户端连接的并发映射 - key:客户端通道, value:客户端信息
    private static Map<SocketChannel, ClientInfo> clients = new ConcurrentHashMap<>();
    // 客户端ID计数器
    private static int clientIdCounter = 0;
    // 服务器运行状态
    private static boolean isRunning = true;
    
    /**
     * 程序主入口方法
     * @param args 命令行参数
     * @throws IOException 如果发生I/O异常
     */
    public static void main(String[] args) throws IOException {
        // 1. 打开选择器 - 用于监控服务器通道和所有客户端通道
        Selector selector = Selector.open();
        
        // 2. 打开服务器套接字通道
        ServerSocketChannel serverChannel = ServerSocketChannel.open();
        // 3. 配置为非阻塞模式
        serverChannel.configureBlocking(false);
        // 4. 绑定到指定端口
        serverChannel.socket().bind(new InetSocketAddress(PORT));
        // 5. 注册接受连接事件到选择器
        serverChannel.register(selector, SelectionKey.OP_ACCEPT);
        
        System.out.println("NIO聊天服务器正在端口" + PORT + "运行...");
        System.out.println("输入'quit'关闭服务器。");
        
        // 启动控制台输入监听线程，用于接收关闭命令
        startConsoleInputThread();
        
        // 主事件循环 - NIO服务器的核心处理逻辑
        while (isRunning) {
            try {
                // 等待事件发生，超时时间1000ms
                // 返回值：就绪通道的数量
                if (selector.select(1000) == 0) {
                    // 没有事件发生，继续下一次循环
                    continue;
                }
                
                // 获取所有就绪的事件键集合
                Set<SelectionKey> selectedKeys = selector.selectedKeys();
                Iterator<SelectionKey> keyIterator = selectedKeys.iterator();
                
                // 遍历处理所有就绪事件
                while (keyIterator.hasNext()) {
                    SelectionKey key = keyIterator.next();
                    // 移除已处理的事件键，避免重复处理
                    keyIterator.remove();
                    
                    // 检查事件键是否有效
                    if (!key.isValid()) {
                        continue;
                    }
                    
                    // 处理客户端连接请求
                    if (key.isAcceptable()) {
                        handleAccept(key, selector);
                    } 
                    // 处理客户端数据读取
                    else if (key.isReadable()) {
                        handleRead(key);
                    }
                }
            } catch (IOException e) {
                if (isRunning) {
                    System.err.println("服务器处理事件时出错: " + e.getMessage());
                }
            }
        }
        
        // 关闭服务器，释放所有资源
        closeServer(selector, serverChannel);
    }
    
    /**
     * 处理客户端连接请求
     * @param key 接受连接事件的选择键
     * @param selector 选择器
     * @throws IOException 如果发生I/O异常
     */
    private static void handleAccept(SelectionKey key, Selector selector) throws IOException {
        // 1. 获取服务器通道
        ServerSocketChannel serverChannel = (ServerSocketChannel) key.channel();
        // 2. 接受客户端连接 - 非阻塞模式下，没有连接时返回null
        SocketChannel clientChannel = serverChannel.accept();
        
        // 3. 配置客户端通道为非阻塞模式
        clientChannel.configureBlocking(false);
        // 4. 注册客户端通道的可读事件到选择器
        clientChannel.register(selector, SelectionKey.OP_READ);
        
        // 5. 生成客户端ID
        int clientId = ++clientIdCounter;
        // 6. 创建客户端信息对象
        ClientInfo clientInfo = new ClientInfo(clientId, clientChannel);
        // 7. 添加到客户端映射
        clients.put(clientChannel, clientInfo);
        
        System.out.println("客户端[" + clientId + "] 已连接: " + clientChannel.getRemoteAddress());
        
        // 8. 发送欢迎消息给新客户端
        String welcomeMsg = "欢迎加入聊天室！你是客户端[" + clientId + "]\n" +
                          "使用格式 @[客户端ID]: 消息内容 来发送私信\n" +
                          "例如：@2: Hello，发送给客户端2";
        sendMessageToClient(clientChannel, welcomeMsg);
        
        // 9. 广播新用户加入消息给所有客户端
        broadcastMessage("客户端[" + clientId + "] 加入了聊天室", clientId);
    }
    
    /**
     * 处理客户端数据读取事件
     * @param key 可读事件的选择键
     * @throws IOException 如果发生I/O异常
     */
    private static void handleRead(SelectionKey key) throws IOException {
        // 1. 获取客户端通道
        SocketChannel clientChannel = (SocketChannel) key.channel();
        // 2. 获取客户端信息
        ClientInfo clientInfo = clients.get(clientChannel);
        
        if (clientInfo == null) {
            return;
        }
        
        // 3. 获取客户端的专用缓冲区
        ByteBuffer buffer = clientInfo.getBuffer();
        // 4. 重置缓冲区状态 - clear()将position设为0，limit设为capacity
        buffer.clear();
        
        int bytesRead;
        try {
            // 5. 读取数据到缓冲区
            bytesRead = clientChannel.read(buffer);
        } catch (IOException e) {
            // 6. 发生异常表示客户端异常断开
            disconnectClient(clientChannel, clientInfo);
            return;
        }
        
        // 7. 读取到-1表示客户端正常关闭连接
        if (bytesRead == -1) {
            disconnectClient(clientChannel, clientInfo);
            return;
        }
        
        // 8. 有数据可读
        if (bytesRead > 0) {
            // 9. 切换缓冲区为读模式
            buffer.flip();
            // 10. 解码缓冲区内容为字符串并去除首尾空白
            String message = StandardCharsets.UTF_8.decode(buffer).toString().trim();
            
            if (!message.isEmpty()) {
                // 11. 处理客户端消息
                processClientMessage(clientInfo, message);
            }
        }
    }
    
    /**
     * 处理客户端消息
     * @param clientInfo 客户端信息
     * @param message 客户端发送的消息
     */
    private static void processClientMessage(ClientInfo clientInfo, String message) {
        int clientId = clientInfo.getClientId();
        System.out.println("客户端[" + clientId + "] 说: " + message);
        
        // 检查退出命令
        if (message.equalsIgnoreCase("quit") || message.equalsIgnoreCase("bye")) {
            sendMessageToClient(clientInfo.getChannel(), "再见！");
            disconnectClient(clientInfo.getChannel(), clientInfo);
            return;
        }
        
        // 检查私信格式（@客户端ID: 消息内容）
        if (message.startsWith("@") && message.contains(":")) {
            // 处理私信
            handlePrivateMessage(clientInfo, message);
        } else {
            // 广播消息给所有客户端（除了发送者自己）
            String broadcastMsg = "客户端[" + clientId + "]: " + message;
            broadcastMessage(broadcastMsg, clientId);
        }
    }
    
    /**
     * 处理私信消息
     * @param senderInfo 发送者信息
     * @param message 私信消息
     */
    private static void handlePrivateMessage(ClientInfo senderInfo, String message) {
        try {
            // 解析私信格式：@123: 你好
            int colonIndex = message.indexOf(":");
            // 获取接收者ID字符串
            String recipientIdStr = message.substring(1, colonIndex).trim();
            // 获取消息内容
            String messageContent = message.substring(colonIndex + 1).trim();
            
            // 转换为整数ID
            int recipientId = Integer.parseInt(recipientIdStr);
            
            // 查找接收者通道
            SocketChannel recipientChannel = findClientChannelById(recipientId);
            if (recipientChannel != null) {
                // 发送私信给接收者
                String privateMsg = "【私信】客户端[" + senderInfo.getClientId() + "]对你说: " + messageContent;
                sendMessageToClient(recipientChannel, privateMsg);
                
                // 发送确认消息给发送者
                String confirmMsg = "【私信】已发送给客户端[" + recipientId + "]: " + messageContent;
                sendMessageToClient(senderInfo.getChannel(), confirmMsg);
                
                System.out.println("客户端[" + senderInfo.getClientId() + "] 私信 客户端[" + recipientId + "]: " + messageContent);
            } else {
                // 接收者不存在
                sendMessageToClient(senderInfo.getChannel(), "错误：客户端[" + recipientId + "]不存在或已断开连接");
            }
        } catch (NumberFormatException e) {
            // 客户端ID格式不正确
            sendMessageToClient(senderInfo.getChannel(), "错误：客户端ID格式不正确，请使用整数格式");
        } catch (Exception e) {
            // 其他错误
            sendMessageToClient(senderInfo.getChannel(), "错误：私信发送失败，请检查格式是否正确");
        }
    }
    
    /**
     * 根据客户端ID查找对应的通道
     * @param clientId 客户端ID
     * @return 找到的通道，或null
     */
    private static SocketChannel findClientChannelById(int clientId) {
        for (Map.Entry<SocketChannel, ClientInfo> entry : clients.entrySet()) {
            if (entry.getValue().getClientId() == clientId) {
                return entry.getKey();
            }
        }
        return null;
    }
    
    /**
     * 向指定客户端发送消息
     * @param channel 客户端通道
     * @param message 要发送的消息
     */
    private static void sendMessageToClient(SocketChannel channel, String message) {
        if (channel != null && channel.isConnected()) {
            try {
                // 编码消息为字节序列，并添加换行符
                ByteBuffer buffer = StandardCharsets.UTF_8.encode(message + "\n");
                // 循环写入，确保所有数据都被发送
                while (buffer.hasRemaining()) {
                    channel.write(buffer);
                }
            } catch (IOException e) {
                // 发送失败，可能客户端已断开连接
                ClientInfo clientInfo = clients.get(channel);
                if (clientInfo != null) {
                    disconnectClient(channel, clientInfo);
                }
            }
        }
    }
    
    /**
     * 广播消息给所有客户端（排除指定客户端）
     * @param message 要广播的消息
     * @param excludeClientId 要排除的客户端ID（-1表示不排除任何客户端）
     */
    private static void broadcastMessage(String message, int excludeClientId) {
        for (Map.Entry<SocketChannel, ClientInfo> entry : clients.entrySet()) {
            int clientId = entry.getValue().getClientId();
            // 不发送给排除的客户端
            if (clientId != excludeClientId) {
                sendMessageToClient(entry.getKey(), message);
            }
        }
    }
    
    /**
     * 断开客户端连接
     * @param channel 客户端通道
     * @param clientInfo 客户端信息
     */
    private static void disconnectClient(SocketChannel channel, ClientInfo clientInfo) {
        try {
            int clientId = clientInfo.getClientId();
            // 1. 从客户端映射中移除
            clients.remove(channel);
            
            // 2. 关闭客户端通道
            if (channel.isConnected()) {
                channel.close();
            }
            
            // 3. 广播客户端离开消息
            System.out.println("客户端[" + clientId + "] 断开连接");
            broadcastMessage("客户端[" + clientId + "] 离开了聊天室", -1);
        } catch (IOException e) {
            System.err.println("关闭客户端连接时出错: " + e.getMessage());
        }
    }
    
    /**
     * 启动控制台输入监听线程
     * 用于接收服务器关闭命令
     */
    private static void startConsoleInputThread() {
        new Thread(() -> {
            Scanner scanner = new Scanner(System.in);
            while (true) {
                String input = scanner.nextLine();
                if (input.equalsIgnoreCase("quit")) {
                    // 接收到关闭命令，设置服务器运行状态为false
                    isRunning = false;
                    break;
                }
            }
            scanner.close();
        }).start();
    }
    
    /**
     * 关闭服务器，释放所有资源
     * @param selector 选择器
     * @param serverChannel 服务器通道
     */
    private static void closeServer(Selector selector, ServerSocketChannel serverChannel) {
        System.out.println("正在关闭服务器...");
        
        // 1. 向所有客户端发送关闭消息
        for (SocketChannel channel : clients.keySet()) {
            sendMessageToClient(channel, "服务器正在关闭，连接即将断开...");
            try {
                channel.close();
            } catch (IOException e) {
                // 忽略关闭异常
            }
        }
        // 2. 清空客户端映射
        clients.clear();
        
        try {
            // 3. 关闭选择器
            selector.close();
            // 4. 关闭服务器通道
            serverChannel.close();
        } catch (IOException e) {
            System.err.println("关闭服务器资源时出错: " + e.getMessage());
        }
        
        System.out.println("服务器关闭完成。");
    }
    
    /**
     * 客户端信息内部类
     * 每个客户端拥有独立的缓冲区，避免线程安全问题
     */
    private static class ClientInfo {
        // 客户端ID
        private final int clientId;
        // 客户端通道
        private final SocketChannel channel;
        // 客户端专用缓冲区（避免线程安全问题）
        private final ByteBuffer buffer;
        
        /**
         * 构造函数
         * @param clientId 客户端ID
         * @param channel 客户端通道
         */
        public ClientInfo(int clientId, SocketChannel channel) {
            this.clientId = clientId;
            this.channel = channel;
            // 为每个客户端创建独立的缓冲区
            this.buffer = ByteBuffer.allocate(BUFFER_SIZE);
        }
        
        // getter方法
        public int getClientId() {
            return clientId;
        }
        
        public SocketChannel getChannel() {
            return channel;
        }
        
        public ByteBuffer getBuffer() {
            return buffer;
        }
    }
}