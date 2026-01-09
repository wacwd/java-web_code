package com.itranswarp.learnjava;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * TCP聊天客户端实现
 * 功能：连接到聊天服务器，发送消息并接收其他客户端的消息
 */
public class Client {
    /**
     * 程序主入口方法
     * @param args 命令行参数
     * @throws IOException 如果发生输入输出异常
     */
    public static void main(String[] args) throws IOException {
        // 创建TCP Socket连接到本地服务器的3023端口
        Socket sock = new Socket("localhost", 3023); 
        
        // 使用try-with-resources语句自动关闭输入流资源
        try (InputStream input = sock.getInputStream()) {
            // 使用try-with-resources语句自动关闭输出流资源
            try (OutputStream output = sock.getOutputStream()) {
                // 调用chatHandle方法处理客户端与服务器之间的聊天通信
                chatHandle(input, output);
            }
        }
        // 关闭Socket连接，释放网络资源
        sock.close();
        System.out.println("已断开与服务器的连接。");
    }

    /**
     * 处理TCP聊天通信的核心方法
     * @param input 服务器输入流
     * @param output 服务器输出流
     * @throws IOException 如果发生输入输出异常
     */
    private static void chatHandle(InputStream input, OutputStream output) throws IOException {
        // 创建字符输出流，使用UTF_8编码，包装为缓冲流提高效率
        var writer = new BufferedWriter(new OutputStreamWriter(output, StandardCharsets.UTF_8));
        // 创建字符输入流，使用UTF_8编码，包装为缓冲流提高效率
        var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
        // 创建Scanner对象，用于读取用户从控制台输入的内容
        Scanner scanner = new Scanner(System.in);
        
        System.out.println("已连接到TCP聊天服务器。输入'quit'或'bye'断开连接。");
        System.out.println("输入你的消息:");
        
        // 启动一个线程来接收服务器消息
        Thread receiverThread = new Thread(() -> {
            try {
                String message;
                while ((message = reader.readLine()) != null) {
                    System.out.println(message);
                    System.out.print("> "); // 重新显示输入提示
                }
            } catch (IOException e) {
                System.out.println("与服务器的连接已断开。");
            }
        });
        receiverThread.start();
        
        // 无限循环，持续处理用户输入
        for (;;) {
            System.out.print("> "); // 打印输入提示
            String userInput = scanner.nextLine(); // 读取用户输入的一行内容
            
            // 如果用户输入"quit"或"bye"，则退出循环，结束通信
            if (userInput.equalsIgnoreCase("quit") || userInput.equalsIgnoreCase("bye")) {
                // 发送退出命令给服务器
                writer.write(userInput);
                writer.newLine();
                writer.flush();
                break;
            }
            
            // 将用户输入发送到服务器
            writer.write(userInput);
            writer.newLine(); // 添加换行符，表示一行结束
            writer.flush(); // 刷新缓冲区，确保消息立即发送
        }
        
        scanner.close(); // 关闭Scanner资源
        try {
            receiverThread.join(1000); // 等待接收线程结束
        } catch (InterruptedException e) {
            // 忽略中断异常
        }
    }
}