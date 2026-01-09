package com.itranswarp.learnjava;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Scanner;  

/**
 * UDP聊天服务器
 * 功能：基于UDP协议的聊天服务器，支持接收多个客户端的消息并回复
 * 特点：
 * 1. 无连接通信，不需要建立持久连接
 * 2. 多线程设计，支持并发处理客户端请求
 * 3. 支持通过控制台命令停止服务器
 * 4. 具有异常处理和资源清理机制
 */
public class ChatServer {
    
    /**
     * 程序主入口方法
     * @param args 命令行参数（当前未使用）
     * @throws IOException 如果创建Socket或进行网络IO操作时失败
     */
    public static void main(String[] args) throws IOException {
        // 创建DatagramSocket对象，绑定到6666端口
        // DatagramSocket是UDP通信的核心类，用于发送和接收数据包
        // 绑定端口6666，使客户端可以通过该端口访问服务器
        DatagramSocket serverSocket = new DatagramSocket(6666);
        
        // 输出服务器启动信息
        System.out.println("=== UDP聊天服务器已启动 ===");
        System.out.println("监听端口: " + serverSocket.getLocalPort());
        System.out.println("输入'quit'停止服务器");
        System.out.println("=========================");
        
        // 定义接收消息的缓冲区，大小为1024字节
        // 这个缓冲区用于存储从客户端接收到的原始字节数据
        byte[] buffer = new byte[1024];
        
        // 创建DatagramPacket对象，用于接收客户端发送的数据包
        // DatagramPacket包含数据内容和元信息（如发送方地址和端口）
        DatagramPacket receivePacket = new DatagramPacket(buffer, buffer.length);
        
        // 启动控制台监听线程，用于接收用户输入的停止命令
        // 使用Lambda表达式创建Runnable接口的实现
        Thread consoleThread = new Thread(() -> {
            // 创建Scanner对象，用于读取控制台输入
            Scanner scanner = new Scanner(System.in);
            
            // 无限循环，持续监听控制台输入
            while (true) {
                // 读取用户输入的一行文本
                String input = scanner.nextLine();
                
                // 检查是否输入了停止命令
                if ("quit".equalsIgnoreCase(input)) {
                    System.out.println("正在停止服务器...");
                    // 关闭DatagramSocket，释放资源
                    serverSocket.close();
                    break; // 退出循环
                }
            }
            // 关闭Scanner，释放资源
            scanner.close();
        });
        
        // 将控制台线程设置为守护线程
        // 守护线程会在所有非守护线程结束时自动结束
        consoleThread.setDaemon(true);
        
        // 启动控制台监听线程
        consoleThread.start();
        
        // 主循环：持续处理客户端消息
        // 当Socket关闭时，isClosed()返回true，退出循环
        while (!serverSocket.isClosed()) {
            try {
                // 阻塞等待接收客户端发送的数据包
                // 当有数据包到达时，将数据存入receivePacket对象
                serverSocket.receive(receivePacket);
                
                // 解析客户端消息：将字节数组转换为字符串
                // 使用UTF-8编码确保中文字符正确显示
                // getOffset()和getLength()确保只处理实际接收到的数据
                String clientMessage = new String(
                    receivePacket.getData(), 
                    receivePacket.getOffset(), 
                    receivePacket.getLength(),
                    StandardCharsets.UTF_8
                );
                
                // 获取客户端的IP地址和端口号
                // 这些信息包含在接收到的DatagramPacket中
                String clientAddr = receivePacket.getAddress().getHostAddress();
                int clientPort = receivePacket.getPort();
                
                // 打印客户端消息到控制台
                // 使用printf格式化输出，显示客户端信息和消息内容
                System.out.printf("[%s:%d] %s%n", clientAddr, clientPort, clientMessage);
                
                // 生成响应消息
                // 包含客户端发送的原始消息和当前时间戳
                String response = "服务器收到你的消息: \"" + clientMessage + "\" (" + new Date() + ")";
                
                // 将响应消息转换为字节数组
                // 使用UTF-8编码确保中文字符正确传输
                byte[] responseData = response.getBytes(StandardCharsets.UTF_8);
                
                // 创建响应数据包
                // 设置响应数据、数据长度、客户端地址和端口
                // 这样响应就会发送回原客户端
                DatagramPacket sendPacket = new DatagramPacket(
                    responseData, 
                    responseData.length,
                    receivePacket.getAddress(),  // 客户端的IP地址
                    receivePacket.getPort()      // 客户端的端口号
                );
                
                // 发送响应数据包到客户端
                serverSocket.send(sendPacket);
                
            } catch (IOException e) {
                // 处理IO异常
                // 如果Socket已关闭，退出循环
                if (serverSocket.isClosed()) {
                    break;
                }
                // 否则输出错误信息
                System.err.println("处理客户端消息时发生错误: " + e.getMessage());
            }
        }
        
        // 服务器关闭后的提示信息
        System.out.println("UDP聊天服务器已停止");
    }
}