package client.net;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class SocketClient implements Closeable {
    private Socket socket;
    private BufferedReader in;
    private BufferedWriter out;

    public void connect(String host, int port) throws IOException {
        socket = new Socket(host, port);
        in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));

        // serwer wysyła HELLO po połączeniu
        in.readLine();
    }

    public synchronized String request(String line) throws IOException {
        out.write(line);
        out.newLine();
        out.flush();
        return in.readLine();
    }

    public boolean isConnected() {
        return socket != null && socket.isConnected() && !socket.isClosed();
    }

    @Override
    public void close() throws IOException {
        if (socket != null) socket.close();
    }
}
