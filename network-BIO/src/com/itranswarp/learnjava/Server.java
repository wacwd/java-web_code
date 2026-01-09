package com.itranswarp.learnjava;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * TCP聊天服务器端实现
 * 功能：监听指定端口，接收客户端连接请求，将客户端发送的消息转发给指定客户端（路由功能）
 */
public class Server {
    // 存储所有活动的客户端处理线程
    private static List<ClientHandler> activeHandlers = new ArrayList<>();
    // 服务器是否运行的标志
    private static boolean isRunning = true;
    // 服务器套接字
    private static ServerSocket serverSocket;
    // 客户端ID计数器
    private static int clientIdCounter = 0;

    /**
     * 程序主入口方法
     * @param args 命令行参数
     * @throws IOException 如果发生输入输出异常
     */
    public static void main(String[] args) throws IOException {
        // 创建ServerSocket实例，监听本地3023端口
        serverSocket = new ServerSocket(3023); 
        System.out.println("TCP聊天服务器正在端口3023运行...");
        System.out.println("输入'quit'关闭服务器。");
        
        // 启动一个线程来监听控制台输入
        new Thread(() -> {
            Scanner scanner = new Scanner(System.in);
            while (true) {
                String input = scanner.nextLine();
                if (input.equalsIgnoreCase("quit")) {
                    shutdownServer();
                    break;
                }
            }
            scanner.close();
        }).start();
        
        // 无限循环，持续接受客户端连接
        while (isRunning) {
            try {
                // 阻塞等待客户端连接，连接成功后返回Socket实例
                Socket sock = serverSocket.accept();
                int clientId = ++clientIdCounter;
                // 打印客户端连接信息，显示客户端的IP地址和端口
                System.out.println("客户端[" + clientId + "] 已连接: " + sock.getRemoteSocketAddress());
                // 为每个客户端连接创建一个新的ClientHandler线程
                ClientHandler handler = new ClientHandler(sock, clientId);
                // 添加到活动线程列表
                synchronized (activeHandlers) {
                    activeHandlers.add(handler);
                }
                // 启动线程处理客户端通信
                handler.start();
            } catch (IOException e) {
                if (isRunning) {
                    System.err.println("接受客户端连接时出错: " + e.getMessage());
                }
            }
        }
    }
    
    /**
     * 向所有客户端广播消息
     * @param message 要广播的消息
     * @param excludeClientId 排除的客户端ID（不发送给该客户端）
     */
    public static void broadcastMessage(String message, int excludeClientId) {
        synchronized (activeHandlers) {
            for (ClientHandler handler : activeHandlers) {
                if (handler.getClientId() != excludeClientId) {
                    handler.sendMessage(message);
                }
            }
        }
    }
    
    /**
     * 根据客户端ID查找对应的ClientHandler
     * @param clientId 客户端ID
     * @return 对应的ClientHandler，如果未找到则返回null
     */
    public static ClientHandler findClientHandler(int clientId) {
        synchronized (activeHandlers) {
            for (ClientHandler handler : activeHandlers) {
                if (handler.getClientId() == clientId) {
                    return handler;
                }
            }
        }
        return null;
    }
    
    /**
     * 关闭服务器的方法
     */
    private static void shutdownServer() {
        isRunning = false;
        System.out.println("正在关闭服务器...");
        
        // 向所有客户端发送服务器关闭消息
        synchronized (activeHandlers) {
            for (ClientHandler handler : activeHandlers) {
                handler.sendMessage("服务器正在关闭，连接即将断开...");
                handler.closeConnection();
            }
            activeHandlers.clear();
        }
        
        // 关闭服务器套接字
        if (serverSocket != null && !serverSocket.isClosed()) {
            try {
                serverSocket.close();
            } catch (IOException e) {
                System.err.println("关闭服务器套接字时出错: " + e.getMessage());
            }
        }
        
        System.out.println("服务器关闭完成。");
    }
    
    /**
     * 从活动列表中移除客户端处理线程
     */
    public static void removeHandler(ClientHandler handler) {
        synchronized (activeHandlers) {
            activeHandlers.remove(handler);
        }
    }
}

/**
 * 客户端连接处理类
 * 继承Thread类，用于在独立线程中处理每个客户端的聊天通信
 */
class ClientHandler extends Thread {
    // 保存与客户端通信的Socket实例
    Socket sock;
    // 字符输出流
    BufferedWriter writer;
    // 字符输入流
    BufferedReader reader;
    // 客户端ID
    private int clientId;

    /**
     * 构造方法
     * @param sock 客户端Socket连接
     * @param clientId 客户端ID
     */
    public ClientHandler(Socket sock, int clientId) {
        this.sock = sock;
        this.clientId = clientId;
    }
    
    /**
     * 获取客户端ID
     * @return 客户端ID
     */
    public int getClientId() {
        return clientId;
    }

    /**
     * 线程执行方法
     * 负责处理客户端的输入输出流，实现聊天通信逻辑
     */
    @Override
    public void run() {
        try {
            // 获取客户端输入流，用于读取客户端发送的数据
            InputStream input = this.sock.getInputStream();
            // 获取客户端输出流，用于向客户端发送数据
            OutputStream output = this.sock.getOutputStream();
            
            // 创建字符输出流，使用UTF_8编码，包装为缓冲流提高效率
            writer = new BufferedWriter(new OutputStreamWriter(output, StandardCharsets.UTF_8));
            // 创建字符输入流，使用UTF_8编码，包装为缓冲流提高效率
            reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
            
            // 向客户端发送欢迎消息
            sendMessage("欢迎加入聊天室！你是客户端[" + clientId + "]");
            sendMessage("使用格式 @[客户端ID]: 消息内容 来发送私信");
            sendMessage("例如：@2: Hello，发送给客户端2");
            // 向其他客户端广播新用户加入消息
            Server.broadcastMessage("客户端[" + clientId + "] 加入了聊天室", clientId);
            
            // 调用chatHandle方法处理具体的聊天通信逻辑
            chatHandle();
        } catch (Exception e) {
            // 发生异常时尝试关闭Socket连接
            closeConnection();
            // 打印客户端断开连接的信息
            System.out.println("客户端[" + clientId + "] 断开连接: " + this.sock.getRemoteSocketAddress());
        } finally {
            // 从活动列表中移除
            Server.removeHandler(this);
            // 广播用户离开消息
            Server.broadcastMessage("客户端[" + clientId + "] 离开了聊天室", -1);
        }
    }

    /**
     * 处理客户端聊天通信的核心方法
     * @throws IOException 如果发生输入输出异常
     */
    private void chatHandle() throws IOException {
        // 无限循环，持续处理客户端请求
        for (;;) {
            // 读取客户端发送的一行数据
            String clientMessage = reader.readLine();
            // 如果客户端发送null（连接关闭），则结束通信
            if (clientMessage == null) {
                break;
            }
            
            // 打印客户端发送的消息
            System.out.println("客户端[" + clientId + "] 说: " + clientMessage);
            
            // 检查是否是退出命令
            if (clientMessage.equalsIgnoreCase("quit") || clientMessage.equalsIgnoreCase("bye")) {
                sendMessage("再见！");
                break;
            }
            
            // 检查是否是私信格式 @[id]: message
            if (clientMessage.startsWith("@") && clientMessage.contains(":")) {
                try {
                    // 解析接收者ID
                    int recipientIdStart = 1;
                    int recipientIdEnd = clientMessage.indexOf(":");
                    String recipientIdStr = clientMessage.substring(recipientIdStart, recipientIdEnd).trim();
                    int recipientId = Integer.parseInt(recipientIdStr);
                    
                    // 解析消息内容
                    String messageContent = clientMessage.substring(recipientIdEnd + 1).trim();
                    
                    // 查找接收者的Handler
                    ClientHandler recipientHandler = Server.findClientHandler(recipientId);
                    if (recipientHandler != null) {
                        // 发送私信给指定客户端
                        String privateMessage = "【私信】客户端[" + clientId + "]对你说: " + messageContent;
                        recipientHandler.sendMessage(privateMessage);
                        
                        // 给发送者一个确认
                        sendMessage("【私信】已发送给客户端[" + recipientId + "]: " + messageContent);
                        
                        System.out.println("客户端[" + clientId + "] 私信 客户端[" + recipientId + "]: " + messageContent);
                    } else {
                        // 接收者不存在
                        sendMessage("错误：客户端[" + recipientId + "]不存在或已断开连接");
                    }
                } catch (NumberFormatException e) {
                    // ID格式错误
                    sendMessage("错误：客户端ID格式不正确，请使用整数格式");
                } catch (Exception e) {
                    // 其他错误
                    sendMessage("错误：私信发送失败，请检查格式是否正确");
                }
            } else {
                // 不是私信格式，继续使用广播模式
                String broadcastMessage = "客户端[" + clientId + "]: " + clientMessage;
                Server.broadcastMessage(broadcastMessage, clientId);
            }
        }
    }
    
    /**
     * 向客户端发送消息
     * @param message 要发送的消息
     */
    public void sendMessage(String message) {
        if (writer != null) {
            try {
                writer.write(message);
                writer.newLine();
                writer.flush();
            } catch (IOException e) {
                // 发送失败，关闭连接
                closeConnection();
            }
        }
    }
    
    /**
     * 关闭客户端连接的方法
     */
    public void closeConnection() {
        // 关闭输入流
        if (reader != null) {
            try {
                reader.close();
            } catch (IOException e) {
                // 忽略关闭时的异常
            }
        }
        
        // 关闭输出流
        if (writer != null) {
            try {
                writer.close();
            } catch (IOException e) {
                // 忽略关闭时的异常
            }
        }
        
        // 关闭Socket连接
        if (this.sock != null && !this.sock.isClosed()) {
            try {
                this.sock.close();
            } catch (IOException e) {
                // 忽略关闭时的异常
            }
        }
    }
}