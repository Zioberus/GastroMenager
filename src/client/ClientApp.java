package client;

import client.net.SocketClient;
import client.session.ClientSession;
import client.ui.LoginView;
import client.ui.MainView;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class ClientApp extends Application {

    private final ClientSession session = new ClientSession();
    private final SocketClient socketClient = new SocketClient();

    @Override
    public void start(Stage stage) {
        stage.setTitle("GastroMenager - Client (JavaFX)");

        showLogin(stage);

        stage.setWidth(520);
        stage.setHeight(520);
        stage.show();
    }

    private void showLogin(Stage stage) {
        LoginView loginView = new LoginView(socketClient, session, () -> showMain(stage));
        stage.setScene(new Scene(loginView));
    }

    private void showMain(Stage stage) {
        MainView mainView = new MainView(socketClient, session, () -> {
            try { socketClient.close(); } catch (Exception ignored) {}
            session.clear();
            showLogin(stage);
        });
        stage.setScene(new Scene(mainView));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
