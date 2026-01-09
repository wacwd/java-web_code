package com.itranswarp.learnjava;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;

/**
 * UDP客户端示例
 * 功能：通过UDP协议与服务器进行请求-响应式通信
 * 注意：UDP是无连接协议，这里的"connect"只是设置默认目标地址
 */
public class Client {
	/**
	 * 程序主入口方法
	 * @param args 命令行参数
	 * @throws IOException 处理网络IO异常
	 * @throws InterruptedException 处理线程休眠异常
	 */
	public static void main(String[] args) throws IOException, InterruptedException {
		// 创建DatagramSocket实例，使用随机端口
		// UDP使用DatagramSocket进行通信，无需预先建立连接
		DatagramSocket ds = new DatagramSocket();
		
		// 设置接收超时时间为1秒
		// 如果超过1秒没有收到服务器响应，将抛出SocketTimeoutException
		ds.setSoTimeout(1000);
		
		// 连接到指定服务器和端口
		// 注意：UDP的connect只是设置默认目标地址，不是真正的TCP连接
		// 后续发送可以不指定地址，直接使用此默认地址
		ds.connect(InetAddress.getByName("localhost"), 6666); 
		
		// 声明DatagramPacket引用，用于发送和接收数据
		DatagramPacket packet = null;
		
		// 发送5次请求
		for (int i = 0; i < 5; i++) {
			// 要发送的命令数组
			String[] commands = { "date", "time", "datetime", "weather", "hello" };
			String cmd = commands[i];
			
			// 将字符串转换为字节数组（使用平台默认编码）
			byte[] data = cmd.getBytes();
			
			// 创建发送数据包，包含数据内容和长度
			// 因为已调用connect，无需指定目标地址
			packet = new DatagramPacket(data, data.length);
			
			// 发送数据包到服务器
			ds.send(packet);
			
			// 接收服务器响应
			byte[] buffer = new byte[1024]; // 创建接收缓冲区
			packet = new DatagramPacket(buffer, buffer.length); // 接收数据包
			
			// 阻塞等待接收数据，超时将抛出异常
			ds.receive(packet);
			
			// 解析服务器响应
			// 从数据包中提取有效数据，注意不要使用整个buffer
			String resp = new String(packet.getData(), packet.getOffset(), packet.getLength());
			
			// 打印请求和响应
			System.out.println(cmd + " >>> " + resp);
			
			// 等待1.5秒再发送下一个请求
			Thread.sleep(1500);
		}
		
		// 断开UDP"连接"
		// 实际上只是清除默认目标地址，不影响端口占用
		ds.disconnect();
		
		// 关闭DatagramSocket，释放资源
		ds.close();
		
		// 打印断开连接信息
		System.out.println("disconnected.");
	}
}