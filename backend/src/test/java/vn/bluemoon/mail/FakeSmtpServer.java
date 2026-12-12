package vn.bluemoon.mail;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Minimal in-process SMTP server (no auth, no TLS) that records each accepted message. */
final class FakeSmtpServer implements AutoCloseable {

  record Received(String recipient, String data) {}

  private final ServerSocket server;
  private final List<Received> messages = new CopyOnWriteArrayList<>();
  private final Thread thread;

  FakeSmtpServer() throws IOException {
    server = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
    thread = new Thread(this::serve, "fake-smtp");
    thread.setDaemon(true);
    thread.start();
  }

  int port() {
    return server.getLocalPort();
  }

  List<Received> messages() {
    return messages;
  }

  private void serve() {
    while (!server.isClosed()) {
      try (Socket socket = server.accept()) {
        handle(socket);
      } catch (IOException ignored) {
        // Closed while waiting, or a client dropped the connection.
      }
    }
  }

  private void handle(Socket socket) throws IOException {
    BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
    BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
    reply(out, "220 fake ESMTP");
    String recipient = "";
    String line;
    while ((line = in.readLine()) != null) {
      String command = line.toUpperCase();
      if (command.startsWith("EHLO")) {
        reply(out, "250 fake");
      } else if (command.startsWith("HELO") || command.startsWith("MAIL FROM") || command.startsWith("RSET")) {
        reply(out, "250 OK");
      } else if (command.startsWith("RCPT TO")) {
        recipient = line.substring(line.indexOf('<') + 1, line.indexOf('>'));
        reply(out, "250 OK");
      } else if (command.equals("DATA")) {
        reply(out, "354 go ahead");
        List<String> lines = new ArrayList<>();
        while ((line = in.readLine()) != null && !line.equals(".")) {
          lines.add(line.startsWith("..") ? line.substring(1) : line);
        }
        messages.add(new Received(recipient, String.join("\r\n", lines)));
        reply(out, "250 queued");
      } else if (command.startsWith("QUIT")) {
        reply(out, "221 bye");
        return;
      } else {
        reply(out, "502 unsupported");
      }
    }
  }

  private static void reply(BufferedWriter out, String text) throws IOException {
    out.write(text + "\r\n");
    out.flush();
  }

  @Override
  public void close() throws IOException {
    server.close();
  }
}
