package com.github.rshtishi.bankws.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class SoapPublisherNodelayTest {

	private static final String REQUEST_BODY = "<S:Envelope xmlns:S=\"http://schemas.xmlsoap.org/soap/envelope/\" "
			+ "xmlns:ser=\"http://service.bankws.rshtishi.github.com/\"><S:Body><ser:getTrasactionsForClient>"
			+ "<arg0>rshtishi</arg0></ser:getTrasactionsForClient></S:Body></S:Envelope>";

	@Autowired
	private SoapProperties soapProperties;

	@Test
	public void testEndpointServerDisablesNagle() {
		assertEquals("true", System.getProperty(SoapPublisher.NODELAY_PROPERTY));
	}

	@Test
	public void testKeepAliveResponsesAreNotDelayed() throws Exception {
		SoapProperties.Endpoint endpoint = soapProperties.getEndpoint();
		byte[] request = ("POST /" + endpoint.getName() + " HTTP/1.1\r\nHost: " + endpoint.getHost() + "\r\n"
				+ "Content-Type: text/xml\r\nContent-Length: " + REQUEST_BODY.getBytes(StandardCharsets.UTF_8).length
				+ "\r\n\r\n" + REQUEST_BODY).getBytes(StandardCharsets.UTF_8);
		try (Socket socket = new Socket(endpoint.getHost(), endpoint.getPort())) {
			socket.setTcpNoDelay(true);
			socket.setSoTimeout(5000);
			OutputStream out = socket.getOutputStream();
			InputStream in = socket.getInputStream();
			for (int i = 0; i < 5; i++) {
				exchange(out, in, request);
			}
			long[] millis = new long[11];
			for (int i = 0; i < millis.length; i++) {
				long start = System.nanoTime();
				exchange(out, in, request);
				millis[i] = (System.nanoTime() - start) / 1_000_000;
			}
			Arrays.sort(millis);
			// With Nagle on the server, each keep-alive response waits for the client's delayed ACK (~40 ms on Linux).
			assertTrue(millis[millis.length / 2] < 20, "median keep-alive response took " + millis[millis.length / 2] + " ms");
		}
	}

	private static void exchange(OutputStream out, InputStream in, byte[] request) throws Exception {
		out.write(request);
		out.flush();
		String headers = readHeaders(in);
		assertTrue(headers.startsWith("HTTP/1.1 200"), headers);
		if (headers.toLowerCase().contains("transfer-encoding: chunked")) {
			readChunked(in);
		} else {
			int length = Integer.parseInt(headers.toLowerCase().split("content-length:")[1].split("\r\n")[0].trim());
			in.readNBytes(length);
		}
	}

	private static String readHeaders(InputStream in) throws Exception {
		ByteArrayOutputStream buffer = new ByteArrayOutputStream();
		int matched = 0;
		while (matched < 4) {
			int b = in.read();
			if (b < 0) {
				throw new IllegalStateException("connection closed");
			}
			buffer.write(b);
			matched = (b == (matched % 2 == 0 ? '\r' : '\n')) ? matched + 1 : (b == '\r' ? 1 : 0);
		}
		return buffer.toString(StandardCharsets.ISO_8859_1);
	}

	private static void readChunked(InputStream in) throws Exception {
		while (true) {
			int size = Integer.parseInt(readLine(in).split(";")[0].trim(), 16);
			if (size == 0) {
				readLine(in);
				return;
			}
			in.readNBytes(size);
			readLine(in);
		}
	}

	private static String readLine(InputStream in) throws Exception {
		ByteArrayOutputStream buffer = new ByteArrayOutputStream();
		int b;
		while ((b = in.read()) != '\n') {
			if (b < 0) {
				throw new IllegalStateException("connection closed");
			}
			if (b != '\r') {
				buffer.write(b);
			}
		}
		return buffer.toString(StandardCharsets.ISO_8859_1);
	}

}
