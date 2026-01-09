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
 * TCP Echo服务器端实现
 * 功能：监听指定端口，接收客户端连接请求，将客户端发送的消息原样回显给客户端
 */
public class Server {
	// 存储所有活动的客户端处理线程
	private static List<EchoHandler> activeHandlers = new ArrayList<>();
	// 服务器是否运行的标志
	private static boolean isRunning = true;
	// 服务器套接字
	private static ServerSocket serverSocket;

	/**
	 * 程序主入口方法
	 * @param args 命令行参数
	 * @throws IOException 如果发生输入输出异常
	 */
	public static void main(String[] args) throws IOException {
		// 创建ServerSocket实例，监听本地3023端口
		serverSocket = new ServerSocket(3023); 
		System.out.println("TCP Echo Server is running on port 3023...");
		System.out.println("Type 'quit' to shutdown the server.");
		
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
				// 打印客户端连接信息，显示客户端的IP地址和端口
				System.out.println("Client connected: " + sock.getRemoteSocketAddress());
				// 为每个客户端连接创建一个新的EchoHandler线程
				EchoHandler handler = new EchoHandler(sock);
				// 添加到活动线程列表
				synchronized (activeHandlers) {
					activeHandlers.add(handler);
				}
				// 启动线程处理客户端通信
				handler.start();
			} catch (IOException e) {
				if (isRunning) {
					System.err.println("Error accepting client connection: " + e.getMessage());
				}
			}
		}
	}
	
	/**
	 * 关闭服务器的方法
	 */
	private static void shutdownServer() {
		isRunning = false;
		System.out.println("Shutting down server...");
		
		// 关闭所有活动的客户端连接
		synchronized (activeHandlers) {
			for (EchoHandler handler : activeHandlers) {
				handler.closeConnection();
			}
			activeHandlers.clear();
		}
		
		// 关闭服务器套接字
		if (serverSocket != null && !serverSocket.isClosed()) {
			try {
				serverSocket.close();
			} catch (IOException e) {
				System.err.println("Error closing server socket: " + e.getMessage());
			}
		}
		
		System.out.println("Server shutdown completed.");
	}
	
	/**
	 * 从活动列表中移除客户端处理线程
	 */
	public static void removeHandler(EchoHandler handler) {
		synchronized (activeHandlers) {
			activeHandlers.remove(handler);
		}
	}
}

/**
 * Echo客户端连接处理类
 * 继承Thread类，用于在独立线程中处理每个客户端的回显通信
 */
class EchoHandler extends Thread {
	// 保存与客户端通信的Socket实例
	Socket sock;
	// 字符输出流
	BufferedWriter writer;
	// 字符输入流
	BufferedReader reader;

	/**
	 * 构造方法
	 * @param sock 客户端Socket连接
	 */
	public EchoHandler(Socket sock) {
		this.sock = sock;
	}

	/**
	 * 线程执行方法
	 * 负责处理客户端的输入输出流，实现回显通信逻辑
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
			
			// 调用echoHandle方法处理具体的回显通信逻辑
			echoHandle();
		} catch (Exception e) {
			// 发生异常时尝试关闭Socket连接
			closeConnection();
			// 打印客户端断开连接的信息
			System.out.println("Client disconnected: " + this.sock.getRemoteSocketAddress());
		} finally {
			// 从活动列表中移除
			Server.removeHandler(this);
		}
	}

	/**
	 * 处理客户端回显通信的核心方法
	 * @throws IOException 如果发生输入输出异常
	 */
	private void echoHandle() throws IOException {
		// 无限循环，持续处理客户端请求
		for (;;) {
			// 读取客户端发送的一行数据
			String clientMessage = reader.readLine();
			// 如果客户端发送null（连接关闭），则结束通信
			if (clientMessage == null) {
				break;
			}
			
			// 打印客户端发送的消息
			System.out.println("Received from " + this.sock.getRemoteSocketAddress() + ": " + clientMessage);
			
			// 检查是否是退出命令
			if (clientMessage.equalsIgnoreCase("quit") || clientMessage.equalsIgnoreCase("bye")) {
				writer.write("Goodbye!");
				writer.newLine();
				writer.flush();
				break;
			}
			
			// 将客户端发送的消息原样回显给客户端
			writer.write(clientMessage);
			writer.newLine(); // 添加换行符，表示一行结束
			writer.flush(); // 刷新缓冲区，确保消息立即发送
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
