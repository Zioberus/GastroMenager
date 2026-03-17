package server;

import server.net.ClientHandler;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ServerMain {

    public static final int PORT = 5555;

    public static void main(String[] args) {
        ExecutorService pool = Executors.newFixedThreadPool(30);

        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.println("[SERVER] Listening on port " + PORT);

            while (true) {
                Socket client = serverSocket.accept();
                System.out.println("[SERVER] Client connected: " + client.getRemoteSocketAddress());
                pool.submit(new ClientHandler(client));
            }

        } catch (IOException e) {
            System.err.println("[SERVER] Fatal error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
