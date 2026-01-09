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

/**
 * 基于TCP协议的服务器端实现
 * 功能：监听指定端口，接收客户端连接请求，使用多线程处理每个客户端的通信
 * Learn Java from https://www.liaoxuefeng.com/
 * 
 * @author liaoxuefeng
 */
public class Server {
	/**
	 * 程序主入口方法
	 * @param args 命令行参数
	 * @throws IOException 如果发生输入输出异常
	 */
	public static void main(String[] args) throws IOException {
		// 创建ServerSocket实例，监听本地3023端口
		ServerSocket ss = new ServerSocket(3023); 
		System.out.println("server is running...");
		
		// 无限循环，持续接受客户端连接
		for (;;) {
			// 阻塞等待客户端连接，连接成功后返回Socket实例
			Socket sock = ss.accept();
			// 打印客户端连接信息，显示客户端的IP地址和端口
			System.out.println("connected from " + sock.getRemoteSocketAddress());
			// 为每个客户端连接创建一个新的Handler线程
			Thread t = new Handler(sock);
			// 启动线程处理客户端通信
			t.start();
		}
	}
}

/**
 * 客户端连接处理类
 * 继承Thread类，用于在独立线程中处理每个客户端的通信
 */
class Handler extends Thread {
	// 保存与客户端通信的Socket实例
	Socket sock;

	/**
	 * 构造方法
	 * @param sock 客户端Socket连接
	 */
	public Handler(Socket sock) {
		this.sock = sock;
	}

	/**
	 * 线程执行方法
	 * 负责处理客户端的输入输出流，实现通信逻辑
	 */
	@Override
	public void run() {
		try (
			// 获取客户端输入流，用于读取客户端发送的数据
			InputStream input = this.sock.getInputStream();
		) {
			try (
				// 获取客户端输出流，用于向客户端发送数据
				OutputStream output = this.sock.getOutputStream();
			) {
				// 调用handle方法处理具体的通信逻辑
				handle(input, output);
			}
		} catch (Exception e) {
			// 发生异常时尝试关闭Socket连接
			try {
				this.sock.close();
			} catch (IOException ioe) {
				// 忽略关闭时的异常
			}
			// 打印客户端断开连接的信息
			System.out.println("client disconnected.");
		}
	}

	/**
	 * 处理客户端通信的核心方法
	 * @param input 客户端输入流
	 * @param output 客户端输出流
	 * @throws IOException 如果发生输入输出异常
	 */
	private void handle(InputStream input, OutputStream output) throws IOException {
		// 创建字符输出流，使用UTF_8编码，包装为缓冲流提高效率
		var writer = new BufferedWriter(new OutputStreamWriter(output, StandardCharsets.UTF_8));
		// 创建字符输入流，使用UTF_8编码，包装为缓冲流提高效率
		var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
		
		// 向客户端发送欢迎消息
		writer.write("hello\n");
		// 刷新缓冲区，确保消息立即发送
		writer.flush();
		
		// 无限循环，持续处理客户端请求
		for (;;) {
			// 读取客户端发送的一行数据
			String s = reader.readLine();
			// 如果客户端发送"bye"，则结束通信
			if (s.equals("bye")) {
				// 向客户端发送再见消息
				writer.write("bye\n");
				// 刷新缓冲区
				writer.flush();
				// 跳出循环，结束通信
				break;
			}
			// 否则，回显客户端发送的数据，前面加上"ok: "前缀
			writer.write("ok: " + s + "\n");
			// 刷新缓冲区
			writer.flush();
		}
	}
}