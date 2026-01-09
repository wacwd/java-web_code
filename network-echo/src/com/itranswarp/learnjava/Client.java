// 创建新的TCP Echo模型项目，包含Client.java和Server.java

// 1. Client.java 内容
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
 * TCP Echo客户端实现
 * 功能：向服务器发送消息，并接收服务器的回显响应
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
				// 调用echoHandle方法处理客户端与服务器之间的回显通信
				echoHandle(input, output);
			}
		}
		// 关闭Socket连接，释放网络资源
		sock.close();
		System.out.println("disconnected from server.");
	}

	/**
	 * 处理TCP回显通信的核心方法
	 * @param input 服务器输入流
	 * @param output 服务器输出流
	 * @throws IOException 如果发生输入输出异常
	 */
	private static void echoHandle(InputStream input, OutputStream output) throws IOException {
		// 创建字符输出流，使用UTF_8编码，包装为缓冲流提高效率
		var writer = new BufferedWriter(new OutputStreamWriter(output, StandardCharsets.UTF_8));
		// 创建字符输入流，使用UTF_8编码，包装为缓冲流提高效率
		var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
		// 创建Scanner对象，用于读取用户从控制台输入的内容
		Scanner scanner = new Scanner(System.in);
		
		System.out.println("Connected to TCP Echo Server. Type 'quit' or 'bye' to disconnect.");
		System.out.println("Type your message:");
		
		// 无限循环，持续处理用户输入和服务器响应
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
			
			// 接收服务器的回显响应
			String serverEcho = reader.readLine();
			// 打印服务器的回显响应
			System.out.println("< Server Echo: " + serverEcho);
		}
		
		scanner.close(); // 关闭Scanner资源
	}
}