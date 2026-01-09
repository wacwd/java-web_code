package com.itranswarp.learnjava;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Scanner;
import java.util.Set;

/**
 * NIO聊天客户端实现
 * 使用非阻塞I/O与服务器通信
 * 核心技术：Selector(选择器) + SocketChannel(套接字通道) + ByteBuffer(缓冲区)
 */
public class Client {
    // 服务器地址
    private static final String HOST = "localhost";
    // 服务器端口
    private static final int PORT = 3023;
    // 缓冲区大小（字节）
    private static final int BUFFER_SIZE = 1024;
    
    // 客户端运行状态
    private static boolean isRunning = true;
    // 客户端套接字通道
    private static SocketChannel channel;
    // NIO选择器，用于监控通道事件
    private static Selector selector;
    
    /**
     * 程序主入口方法
     * @param args 命令行参数
     * @throws IOException 如果发生I/O异常
     */
    public static void main(String[] args) throws IOException {
        try {
            // 1. 打开选择器 - NIO的核心组件，用于监控多个通道的事件
            selector = Selector.open();
            
            // 2. 打开套接字通道 - NIO的通道，用于非阻塞通信
            channel = SocketChannel.open();
            // 3. 配置为非阻塞模式 - NIO的关键特性
            channel.configureBlocking(false);
            // 4. 发起连接请求 - 非阻塞模式下，connect()会立即返回
            channel.connect(new InetSocketAddress(HOST, PORT));
            // 5. 注册连接事件到选择器 - OP_CONNECT表示连接完成事件
            channel.register(selector, SelectionKey.OP_CONNECT);
            
            System.out.println("正在连接到NIO聊天服务器...");
            
            // 6. 启动用户输入线程 - 独立线程处理用户输入，避免阻塞事件循环
            Thread inputThread = new Thread(Client::handleUserInput);
            inputThread.setDaemon(true); // 设置为守护线程，主程序退出时自动结束
            inputThread.start();
            
            // 7. 主事件循环 - NIO的核心处理逻辑
            while (isRunning) {
                // select()方法：阻塞等待事件发生，超时时间1000ms
                // 返回值：就绪通道的数量
                if (selector.select(1000) == 0) {
                    // 没有事件发生，继续下一次循环
                    continue;
                }
                
                // 获取所有就绪的事件键集合
                Set<SelectionKey> selectedKeys = selector.selectedKeys();
                Iterator<SelectionKey> keyIterator = selectedKeys.iterator();
                
                // 遍历所有就绪事件
                while (keyIterator.hasNext()) {
                    SelectionKey key = keyIterator.next();
                    // 必须移除已处理的事件键，否则会重复处理
                    keyIterator.remove();
                    
                    // 检查事件键是否有效（通道是否关闭）
                    if (!key.isValid()) {
                        continue;
                    }
                    
                    // 处理连接完成事件
                    if (key.isConnectable()) {
                        handleConnect(key);
                    } 
                    // 处理可读事件
                    else if (key.isReadable()) {
                        handleRead(key);
                    }
                    // 注意：NIO客户端通常不需要注册写事件，因为写操作是非阻塞的
                    // 直接调用channel.write()即可
                }
            }
        } finally {
            // 程序结束时关闭所有资源
            closeConnection();
        }
    }
    
    /**
     * 处理连接完成事件
     * @param key 连接事件的选择键
     * @throws IOException 如果发生I/O异常
     */
    private static void handleConnect(SelectionKey key) throws IOException {
        // 从事件键中获取通道
        SocketChannel channel = (SocketChannel) key.channel();
        
        // 检查连接是否正在进行中
        if (channel.isConnectionPending()) {
            // 完成连接过程
            channel.finishConnect();
        }
        
        // 确保通道处于非阻塞模式
        channel.configureBlocking(false);
        // 连接完成后，将通道注册为可读模式，监听服务器发送的数据
        channel.register(selector, SelectionKey.OP_READ);
        
        System.out.println("已连接到NIO聊天服务器。输入'quit'或'bye'断开连接。");
        System.out.print("> ");
    }
    
    /**
     * 处理数据读取事件
     * @param key 可读事件的选择键
     * @throws IOException 如果发生I/O异常
     */
    private static void handleRead(SelectionKey key) throws IOException {
        // 获取通道
        SocketChannel channel = (SocketChannel) key.channel();
        // 创建缓冲区用于读取数据
        ByteBuffer buffer = ByteBuffer.allocate(BUFFER_SIZE);
        
        int bytesRead;
        try {
            // 读取数据到缓冲区 - 非阻塞模式下，立即返回已读取的字节数
            bytesRead = channel.read(buffer);
        } catch (IOException e) {
            // 发生异常表示连接已断开
            System.out.println("\n与服务器的连接已断开。");
            isRunning = false;
            return;
        }
        
        // 读取到-1表示服务器关闭了连接
        if (bytesRead == -1) {
            System.out.println("\n服务器已断开连接。");
            isRunning = false;
            return;
        }
        
        // 有数据可读
        if (bytesRead > 0) {
            // 切换缓冲区为读模式 - flip()将position设为0，limit设为实际读取的字节数
            buffer.flip();
            // 解码缓冲区内容为字符串
            String message = StandardCharsets.UTF_8.decode(buffer).toString();
            // 打印服务器消息
            System.out.print("\r" + message);
            // 重新显示输入提示符
            System.out.print("> ");
        }
    }
    
    /**
     * 处理用户输入
     * 独立线程处理，避免阻塞NIO事件循环
     */
    private static void handleUserInput() {
        Scanner scanner = new Scanner(System.in);
        
        while (isRunning) {
            try {
                // 读取用户输入的一行内容
                if (scanner.hasNextLine()) {
                    String userInput = scanner.nextLine();
                    
                    // 检查退出命令
                    if (userInput.equalsIgnoreCase("quit") || userInput.equalsIgnoreCase("bye")) {
                        // 发送退出命令到服务器
                        sendMessage(userInput);
                        // 设置运行状态为false，退出主循环
                        isRunning = false;
                        break;
                    }
                    
                    // 发送消息到服务器
                    sendMessage(userInput);
                    // 显示输入提示符
                    System.out.print("> ");
                }
                
                // 短暂休眠，减少CPU占用
                Thread.sleep(50);
            } catch (Exception e) {
                if (isRunning) {
                    System.err.println("处理用户输入时出错: " + e.getMessage());
                }
                break;
            }
        }
        
        // 关闭扫描器
        scanner.close();
    }
    
    /**
     * 向服务器发送消息
     * @param message 要发送的消息
     */
    private static void sendMessage(String message) {
        // 检查通道是否有效且已连接
        if (channel != null && channel.isConnected()) {
            try {
                // 编码消息为字节序列，并添加换行符
                ByteBuffer buffer = StandardCharsets.UTF_8.encode(message + "\n");
                // 循环写入，确保所有数据都被发送
                while (buffer.hasRemaining()) {
                    channel.write(buffer);
                }
            } catch (IOException e) {
                System.out.println("发送消息失败: " + e.getMessage());
                isRunning = false;
            }
        }
    }
    
    /**
     * 关闭连接，释放资源
     */
    private static void closeConnection() {
        // 设置运行状态为false
        isRunning = false;
        
        // 关闭通道
        if (channel != null) {
            try {
                channel.close();
            } catch (IOException e) {
                // 忽略关闭异常
            }
        }
        
        // 关闭选择器
        if (selector != null) {
            try {
                selector.close();
            } catch (IOException e) {
                // 忽略关闭异常
            }
        }
        
        System.out.println("已断开与服务器的连接。");
    }
}