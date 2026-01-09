package com.itranswarp.learnjava;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * UDP聊天客户端
 * 功能：基于UDP协议的聊天客户端，实现与服务器的交互式通信
 * 特点：
 * 1. 多线程设计，分离发送和接收逻辑
 * 2. 非阻塞接收，避免UI卡顿
 * 3. 支持用户输入和服务器消息的实时显示
 * 4. 优雅的退出机制和资源清理
 */
public class ChatClient {
    
    /**
     * 程序主入口方法
     * @param args 命令行参数（当前未使用）
     * @throws IOException 如果创建Socket或进行网络IO操作时失败
     */
    public static void main(String[] args) throws IOException {
        // 创建DatagramSocket对象，不指定端口（系统会自动分配可用端口）
        DatagramSocket clientSocket = new DatagramSocket();
        
        // 设置Socket的接收超时时间为500毫秒
        // 这样在调用receive()方法时，如果超过500毫秒没有收到数据，会抛出SocketTimeoutException
        // 实现非阻塞接收的效果
        clientSocket.setSoTimeout(500);
        
        // 设置服务器地址和端口
        // localhost表示本地主机（127.0.0.1）
        InetAddress serverAddress = InetAddress.getByName("localhost");
        int serverPort = 6666; // 服务器监听的端口
        
        // 输出客户端启动信息
        System.out.println("=== UDP聊天客户端 ===");
        System.out.println("已连接到服务器: " + serverAddress + ":" + serverPort);
        System.out.println("输入消息发送，输入'quit'退出");
        System.out.println("====================");
        
        // 创建接收消息的线程
        // 使用Lambda表达式创建Runnable接口的实现
        Thread receiveThread = new Thread(() -> {
            // 定义接收消息的缓冲区，大小为1024字节
            byte[] buffer = new byte[1024];
            // 创建DatagramPacket对象，用于接收服务器发送的数据包
            DatagramPacket receivePacket = new DatagramPacket(buffer, buffer.length);
            
            // 持续接收服务器消息
            // 当Socket关闭时，isClosed()返回true，退出循环
            while (!clientSocket.isClosed()) {
                try {
                    // 尝试接收服务器发送的数据包
                    // 由于设置了超时，如果没有数据到达会抛出SocketTimeoutException
                    clientSocket.receive(receivePacket);
                    
                    // 解析服务器消息：将字节数组转换为字符串
                    String message = new String(
                        receivePacket.getData(), 
                        receivePacket.getOffset(), 
                        receivePacket.getLength(),
                        StandardCharsets.UTF_8
                    );
                    
                    // 打印服务器消息
                    // \r用于清除当前行的输入提示符
                    System.out.println("\r服务器: " + message);
                    // 重新显示输入提示符
                    System.out.print("> ");
                    
                } catch (IOException e) {
                    // 超时异常无需处理，继续循环
                    // 其他IO异常会被捕获并忽略
                }
            }
        });
        
        // 启动接收线程
        receiveThread.start();
        
        // 主线程负责发送消息
        // 创建Scanner对象，用于读取用户输入
        Scanner scanner = new Scanner(System.in);
        
        // 持续发送消息
        while (!clientSocket.isClosed()) {
            // 显示输入提示符
            System.out.print("> ");
            // 读取用户输入的一行文本
            String input = scanner.nextLine();
            
            // 检查是否输入了退出命令
            if ("quit".equalsIgnoreCase(input)) {
                System.out.println("正在退出聊天...");
                break; // 退出循环
            }
            
            try {
                // 将用户输入的消息转换为字节数组
                byte[] sendData = input.getBytes(StandardCharsets.UTF_8);
                
                // 创建发送数据包
                // 设置要发送的数据、数据长度、服务器地址和端口
                DatagramPacket sendPacket = new DatagramPacket(
                    sendData, 
                    sendData.length, 
                    serverAddress, 
                    serverPort
                );
                
                // 发送数据包到服务器
                clientSocket.send(sendPacket);
                
            } catch (IOException e) {
                // 处理发送异常
                System.err.println("发送消息失败: " + e.getMessage());
                break; // 发生错误时退出循环
            }
        }
        
        // 关闭资源
        scanner.close(); // 关闭Scanner
        clientSocket.close(); // 关闭Socket
        
        // 等待接收线程结束
        try {
            receiveThread.join(1000); // 等待最多1秒
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        // 输出程序结束信息
        System.out.println("聊天已结束");
    }
}