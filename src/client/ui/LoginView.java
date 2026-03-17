package client.ui;

import client.net.SocketClient;
import client.session.ClientSession;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

public class LoginView extends VBox {

    public LoginView(SocketClient client, ClientSession session, Runnable onLoginSuccess) {
        setSpacing(10);
        setPadding(new Insets(16));

        Label title = new Label("Logowanie");
        TextField host = new TextField("127.0.0.1");
        host.setPromptText("Host");

        TextField port = new TextField("5555");
        port.setPromptText("Port");

        TextField login = new TextField();
        login.setPromptText("login (np. admin)");

        PasswordField pass = new PasswordField();
        pass.setPromptText("hasło (np. admin)");

        Button btn = new Button("Zaloguj");
        Label status = new Label();

        btn.setOnAction(e -> {
            btn.setDisable(true);
            status.setText("Łączenie...");

            Task<String> task = new Task<>() {
                @Override
                protected String call() throws Exception {
                    String h = host.getText().trim();
                    int p = Integer.parseInt(port.getText().trim());

                    if (!client.isConnected()) {
                        client.connect(h, p);
                    }
                    return client.request("LOGIN|" + login.getText().trim() + "|" + pass.getText());
                }
            };

            task.setOnSucceeded(ev -> {
                btn.setDisable(false);
                String resp = task.getValue();
                status.setText(resp);

                if (resp != null && resp.startsWith("OK|")) {
                    String[] parts = resp.split("\\|", -1);
                    // OK|token|userId|rolaId|imie|nazwisko
                    String token = parts[1];
                    int userId = Integer.parseInt(parts[2]);
                    int rolaId = Integer.parseInt(parts[3]);
                    String imie = parts.length > 4 ? parts[4] : "";
                    String nazwisko = parts.length > 5 ? parts[5] : "";

                    session.setFromLoginResponse(token, userId, rolaId, imie, nazwisko);
                    onLoginSuccess.run();
                }
            });

            task.setOnFailed(ev -> {
                btn.setDisable(false);
                status.setText("Błąd: " + task.getException().getMessage());
            });

            new Thread(task).start();
        });

        getChildren().addAll(title,
                new Label("Host:"), host,
                new Label("Port:"), port,
                new Label("Login:"), login,
                new Label("Hasło:"), pass,
                btn, status);
    }
}
