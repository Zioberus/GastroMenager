package server.net;

import shared.protocol.Protocol;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class ClientHandler implements Runnable {
    private final Socket socket;
    private final CommandDispatcher dispatcher = new CommandDispatcher();

    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    @Override
    public void run() {
        try (
                BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                BufferedWriter out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))
        ) {
            out.write(Protocol.ok("HELLO"));
            out.newLine();
            out.flush();

            String line;
            while ((line = in.readLine()) != null) {
                String response = dispatcher.handle(line);
                out.write(response);
                out.newLine();
                out.flush();
            }

        } catch (Exception e) {
            System.err.println("[SERVER] Client handler error: " + e.getMessage());
        } finally {
            try { socket.close(); } catch (IOException ignored) {}
        }
    }
}
