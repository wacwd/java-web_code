package com.itranswarp.learnjava;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * UDP服务器示例
 * 功能：监听指定端口，接收UDP客户端请求并返回响应
 * 注意：UDP是无连接协议，每个请求都是独立的数据包
 */
public class Server {
	/**
	 * 程序主入口方法
	 * @param args 命令行参数
	 * @throws IOException 处理网络IO异常
	 */
	public static void main(String[] args) throws IOException {
		// 创建DatagramSocket实例，绑定到指定端口6666
		// UDP服务器需要指定监听端口，客户端可以使用随机端口
		DatagramSocket ds = new DatagramSocket(6666);
		
		// 打印服务器启动信息
		System.out.println("server is running...");
		
		// 无限循环，持续处理客户端请求
		for (;;) {
			// 接收客户端请求
			byte[] buffer = new byte[1024]; // 创建接收缓冲区
			
			// 创建接收数据包，指定接收缓冲区和大小
			// UDP数据包包含完整的源地址和目标地址信息
			DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
			
			// 阻塞等待接收客户端数据
			// 接收到数据后，packet将包含客户端的IP和端口信息
			ds.receive(packet);
			
			// 解析客户端请求
			// 使用UTF-8编码从数据包中提取字符串
			// getData()返回整个缓冲区，需要使用getLength()获取实际数据长度
			String cmd = new String(packet.getData(), packet.getOffset(), packet.getLength(), StandardCharsets.UTF_8);
			
			// 处理客户端请求，生成响应内容
			String resp = "bad command"; // 默认响应
			
			// 根据不同命令返回不同结果
			switch (cmd) {
			case "date":
				resp = LocalDate.now().toString(); // 返回当前日期
				break;
			case "time":
				resp = LocalTime.now().withNano(0).toString(); // 返回当前时间（去除纳秒）
				break;
			case "datetime":
				resp = LocalDateTime.now().withNano(0).toString(); // 返回当前日期时间
				break;
			case "weather":
				resp = "sunny, 10~15 C."; // 返回模拟天气
				break;
			}
			
			// 打印请求和响应日志
			System.out.println(cmd + " >>> " + resp);
			
			// 准备响应数据
			// 将响应字符串转换为UTF-8字节数组
			byte[] responseData = resp.getBytes(StandardCharsets.UTF_8);
			
			// 设置数据包内容为响应数据
			// 注意：packet中已包含客户端的IP和端口信息，无需重新指定
			packet.setData(responseData);
			
			// 发送响应数据包给客户端
			ds.send(packet);
		}
	}
}