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

public class Client {
	/**
	 * 程序主入口方法
	 * @param args 命令行参数
	 * @throws IOException 如果发生输入输出异常
	 */
	public static void main(String[] args) throws IOException {
		// 创建TCP Socket连接到本地服务器的3023端口
		// localhost表示本地主机，3023是服务器监听的端口号
		Socket sock = new Socket("localhost", 3023); 
		
		// 使用try-with-resources语句自动关闭输入流资源
		// sock.getInputStream()获取与服务器通信的输入流，用于接收服务器发送的数据
		try (InputStream input = sock.getInputStream()) {
			
			// 使用try-with-resources语句自动关闭输出流资源
			// sock.getOutputStream()获取与服务器通信的输出流，用于向服务器发送数据
			try (OutputStream output = sock.getOutputStream()) {
				
				// 调用handle方法处理客户端与服务器之间的通信逻辑
				// 将输入流和输出流传递给handle方法
				handle(input, output);
			}
		}
		// 关闭Socket连接，释放网络资源
		sock.close();
		
		// 打印断开连接信息
		System.out.println("disconnected.");
	}

	private static void handle(InputStream input, OutputStream output) throws IOException {
		var writer = new BufferedWriter(new OutputStreamWriter(output, StandardCharsets.UTF_8));
		var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
		Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8);
		System.out.println("[server] " + reader.readLine());
		for (;;) {
			System.out.print(">>> "); // 打印提示
			String s = scanner.nextLine(); // 读取一行输入
			writer.write(s);
			writer.newLine();
			writer.flush();
			String resp = reader.readLine();
			System.out.println("<<< " + resp);
			if (resp.equals("bye")) {
				break;
			}
		}
	}
}