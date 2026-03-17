package client.ui;

import client.net.SocketClient;
import client.session.ClientSession;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.control.TableCell;
import javafx.scene.control.ComboBox;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.scene.Scene;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class MainView extends BorderPane {

    private final TextArea logArea = new TextArea();
    private final BorderPane content = new BorderPane();

    private final SocketClient client;
    private final ClientSession session;
    private final Runnable onLogout;

    public MainView(SocketClient client, ClientSession session, Runnable onLogout) {
        this.client = client;
        this.session = session;
        this.onLogout = onLogout;

        setPadding(new Insets(12));

        // TOP BAR
        setTop(buildTopBar());

        // CENTER CONTENT
        content.setPadding(new Insets(10));
        setCenter(content);

        // BOTTOM LOG
        var toggle = new ToggleButton("Log");
        toggle.setSelected(false);

        var bottom = new VBox(6, toggle, logArea);
        bottom.setPadding(new Insets(6, 0, 0, 0));

        logArea.managedProperty().bind(toggle.selectedProperty());
        logArea.visibleProperty().bind(toggle.selectedProperty());

        setBottom(bottom);


        // Start: pokaż menu kafelków
        showDashboard();
    }

    private Node buildTopBar() {
        Label who = new Label("Zalogowano: " + session.getImie() + " " + session.getNazwisko()
                + " | rola_id=" + session.getRolaId() + " | userId=" + session.getUserId());

        Button logoutBtn = new Button("Wyloguj");

        logoutBtn.setOnAction(e -> runCmd("LOGOUT|" + session.getToken(), respOk -> onLogout.run()));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox top = new HBox(10, who, spacer, logoutBtn);
        top.setAlignment(Pos.CENTER_LEFT);
        top.setPadding(new Insets(0, 0, 8, 0));
        return top;
    }

    // =======================
    // DASHBOARD (kafelki)
    // =======================

    private void showDashboard() {
        Label title = new Label("Menu");
        title.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");

        TilePane tiles = new TilePane();
        tiles.setHgap(12);
        tiles.setVgap(12);
        tiles.setPrefColumns(3);
        tiles.setPadding(new Insets(10));

        // responsywne kafelki
        tiles.widthProperty().addListener((obs, oldV, newV) -> {
            double w = newV.doubleValue();
            int cols = w > 900 ? 4 : (w > 650 ? 3 : (w > 420 ? 2 : 1));
            tiles.setPrefColumns(cols);
        });

        List<Module> modules = buildModules();

        for (Module m : modules) {
            if (isAllowed(m.minRole)) {
                Button b = bigTileButton(m.title, m.subtitle);
                b.setOnAction(e -> showModule(m));
                tiles.getChildren().add(b);
            }
        }

        ScrollPane scroll = new ScrollPane(tiles);
        scroll.setFitToWidth(true);

        VBox root = new VBox(10, title, scroll);
        content.setCenter(root);
    }

    private void showModule(Module module) {
        Button back = new Button("← Wróć do menu");
        back.setOnAction(e -> showDashboard());

        Label title = new Label(module.title);
        title.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");

        HBox header = new HBox(10, back, title);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(0, 0, 10, 0));

        Node panel = module.panelFactory.get();

        VBox wrap = new VBox(10, header, panel);
        wrap.setPadding(new Insets(10));
        content.setCenter(wrap);
    }

    private Button bigTileButton(String title, String subtitle) {
        Label t = new Label(title);
        t.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        Label s = new Label(subtitle);
        s.setStyle("-fx-opacity: 0.75;");

        VBox box = new VBox(6, t, s);
        box.setAlignment(Pos.TOP_LEFT);

        Button b = new Button();
        b.setGraphic(box);
        b.setPrefHeight(90);
        b.setMaxWidth(Double.MAX_VALUE);
        b.setStyle("""
                -fx-padding: 14;
                -fx-background-radius: 14;
                -fx-border-radius: 14;
                -fx-border-color: rgba(0,0,0,0.12);
                -fx-background-color: white;
                """);
        b.setOnMouseEntered(e -> b.setStyle("""
                -fx-padding: 14;
                -fx-background-radius: 14;
                -fx-border-radius: 14;
                -fx-border-color: rgba(0,0,0,0.18);
                -fx-background-color: rgba(0,0,0,0.03);
                """));
        b.setOnMouseExited(e -> b.setStyle("""
                -fx-padding: 14;
                -fx-background-radius: 14;
                -fx-border-radius: 14;
                -fx-border-color: rgba(0,0,0,0.12);
                -fx-background-color: white;
                """));
        return b;
    }

    // =======================
    // MODULES (wg roli)
    // =======================

    private enum MinRole { PRACOWNIK, MENADZER, ADMIN }

    private boolean isAllowed(MinRole required) {
        // DB: 1=ADMIN, 2=MENADZER, 3=PRACOWNIK
        int level = switch (session.getRolaId()) {
            case 1 -> 3;
            case 2 -> 2;
            case 3 -> 1;
            default -> 0;
        };
        int req = switch (required) {
            case PRACOWNIK -> 1;
            case MENADZER -> 2;
            case ADMIN -> 3;
        };
        return level >= req;
    }

    private static class Module {
        final String title;
        final String subtitle;
        final MinRole minRole;
        final Supplier<Node> panelFactory;

        Module(String title, String subtitle, MinRole minRole, Supplier<Node> panelFactory) {
            this.title = title;
            this.subtitle = subtitle;
            this.minRole = minRole;
            this.panelFactory = panelFactory;
        }
    }

    private List<Module> buildModules() {
        List<Module> list = new ArrayList<>();

        // PRACOWNIK
        list.add(new Module("Urlopy", "Wnioski urlopowe i niedostępność", MinRole.PRACOWNIK, this::createLeaveView));
        list.add(new Module("Statystyki godzin", "Twoje zmiany + suma miesiąca", MinRole.PRACOWNIK, this::panelStatystykiGodzin));
        list.add(new Module("Czas pracy", "Start/Koniec zmiany", MinRole.PRACOWNIK, this::panelCzasPracy));
        list.add(new Module("Zamknięcie dnia", "Gotówka/Terminal + raport TXT", MinRole.PRACOWNIK, this::panelZamkniecieDnia));
        list.add(new Module("Grafik", "Podgląd grafiku", MinRole.PRACOWNIK, this::panelGrafik));
        list.add(new Module("Magazyn", "Dostawy / zużycie / korekty", MinRole.PRACOWNIK, this::createMagazynView));
        // MENADZER (ma też pracownika)
        list.add(new Module("Eksport", "Lista obecności (CSV)", MinRole.MENADZER, this::panelEksportObecnosci));
        list.add(new Module("Faktury", "Lista + dodaj/edytuj/usuń", MinRole.MENADZER, this::createFakturyView));
        list.add(new Module("Analiza kosztów", "Sumy miesięczne z faktur", MinRole.MENADZER, this::createKosztyAnalizaView));

        list.add(new Module("Godziny pracowników", "Zestawienie miesięczne", MinRole.MENADZER, this::panelGodzinyPracownikow));
        list.add(new Module("Zarządzanie grafikiem", "Tworzenie/edycja grafiku", MinRole.MENADZER, this::panelGrafikMiesiac));
        list.add(new Module("Zatwierdzanie urlopów", "Akceptuj/Odrzuć", MinRole.MENADZER, this::panelPlaceholder));
        list.add(new Module("Raporty / Eksport", "CSV + zestawienia", MinRole.MENADZER, this::panelPlaceholder));

        list.add(new Module("Umowy", "Dodaj / lista", MinRole.MENADZER, this::panelPlaceholder));

        // ADMIN (ma wszystko)
        list.add(new Module("Użytkownicy", "Dodaj / edytuj / aktywuj", MinRole.ADMIN, this::panelPlaceholder));
        list.add(new Module("Role i uprawnienia", "Administracja", MinRole.ADMIN, this::panelPlaceholder));

        return list;
    }

    // =======================
    // PANELS (na razie 2 działające + placeholdery)
    // =======================

    private Node panelCzasPracy() {
        Label status = new Label("Status: ...");
        status.setStyle("-fx-font-weight: bold;");

        Label timer = new Label("Czas trwania: 00:00:00");
        timer.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        Button start = new Button("Start zmiany");
        Button end = new Button("Koniec zmiany");

        HBox buttons = new HBox(10, start, end);

        final javafx.animation.Timeline[] timelineRef = new javafx.animation.Timeline[1];
        final long[] startMsRef = new long[] { -1L };

        Runnable stopTimer = () -> {
            if (timelineRef[0] != null) {
                timelineRef[0].stop();
                timelineRef[0] = null;
            }
            startMsRef[0] = -1L;
            timer.setText("Czas trwania: 00:00:00");
        };

        Runnable startTimer = () -> {
            if (startMsRef[0] <= 0) return;

            if (timelineRef[0] != null) timelineRef[0].stop();

            timelineRef[0] = new javafx.animation.Timeline(
                    new javafx.animation.KeyFrame(javafx.util.Duration.seconds(1), ev -> {
                        long now = System.currentTimeMillis();
                        long sec = Math.max(0, (now - startMsRef[0]) / 1000);

                        long hh = sec / 3600;
                        long mm = (sec % 3600) / 60;
                        long ss = sec % 60;

                        timer.setText(String.format("Czas trwania: %02d:%02d:%02d", hh, mm, ss));
                    })
            );
            timelineRef[0].setCycleCount(javafx.animation.Animation.INDEFINITE);
            timelineRef[0].playFromStart();
        };

        Runnable refresh = () -> {
            String cmd = "SHIFT_STATUS|" + session.getToken();
            runCmd(cmd, resp -> {
                // OK|SHIFT_OPEN|startMs  albo OK|SHIFT_CLOSED
                if (resp == null) return;
                String[] parts = resp.split("\\|", -1);

                if (parts.length >= 2 && "OK".equals(parts[0]) && "SHIFT_CLOSED".equals(parts[1])) {
                    status.setText("Status: brak aktywnej zmiany");
                    stopTimer.run();
                    start.setDisable(false);
                    end.setDisable(true);
                    return;
                }

                if (parts.length >= 3 && "OK".equals(parts[0]) && "SHIFT_OPEN".equals(parts[1])) {
                    long startMs = Long.parseLong(parts[2]);
                    startMsRef[0] = startMs;
                    status.setText("Status: aktywna zmiana");
                    start.setDisable(true);
                    end.setDisable(false);
                    startTimer.run();
                }
            });
        };

        start.setOnAction(e -> runCmd("SHIFT_START|" + session.getToken(), r -> refresh.run()));
        end.setOnAction(e -> runCmd("SHIFT_END|" + session.getToken(), r -> refresh.run()));

        VBox box = new VBox(12,
                new Label("Operacje czasu pracy:"),
                status,
                timer,
                buttons
        );
        box.setPadding(new javafx.geometry.Insets(10));

        // przy wejściu na ekran odśwież status i timer
        refresh.run();

        return box;
    }
    private String displayName(UserItem u) {
        String full = ((u.imie == null ? "" : u.imie.trim()) + " " + (u.nazwisko == null ? "" : u.nazwisko.trim())).trim();
        if (!full.isEmpty()) return full;
        return u.login != null ? u.login : ("ID " + u.id);
    }

    private double prefWidthForHeader(String header) {
        // ~7px na znak + margines, z limitami żeby nie było skrajności
        int len = header == null ? 0 : header.length();
        double w = 18 + (len * 7.0) + 24; // padding + znak + zapas
        return Math.max(110, Math.min(260, w));
    }

    private Node panelGrafikMiesiac() {
        boolean managerPlus = session.getRolaId() <= 2;
        if (!managerPlus) return new Label("Tylko MENADŻER/ADMIN.");

        int currentYear = LocalDate.now().getYear();

        ComboBox<Integer> yearBox = new ComboBox<>();
        for (int y = currentYear - 2; y <= currentYear + 2; y++) yearBox.getItems().add(y);
        yearBox.setValue(currentYear);

        ComboBox<Integer> monthBox = new ComboBox<>();
        for (int m = 1; m <= 12; m++) monthBox.getItems().add(m);
        monthBox.setValue(LocalDate.now().getMonthValue());

        Button btnCreate = new Button("Utwórz grafik");
        Button btnLoad = new Button("Wczytaj");

        Label status = new Label("Status: -");

        // ===== tabela główna (jak excel) =====
        TableView<MonthRow> table = new TableView<>();
        table.setEditable(false);
        table.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY); // ważne dla szerokości kolumn

        // kolumna Data
        TableColumn<MonthRow, String> cDate = new TableColumn<>("Data");
        cDate.setCellValueFactory(d -> d.getValue().dateLabelProperty());
        cDate.setMinWidth(220);
        cDate.setPrefWidth(260);
        table.getColumns().add(cDate);

        // ===== panel sum (po prawej) =====
        VBox sumBox = new VBox(8);
        sumBox.setPadding(new Insets(10));
        Label sumTitle = new Label("Suma H");
        sumTitle.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
        sumBox.getChildren().add(sumTitle);

        // staff list (z USERS_LIST)
        java.util.List<UserItem> staff = new java.util.ArrayList<>();

        // userId -> label sumy
        java.util.Map<Integer, Label> sumLabels = new java.util.HashMap<>();

        // ===== helpers: nazwa i szerokość kolumn =====
        java.util.function.Function<UserItem, String> displayName = (u) -> {
            String im = u.imie == null ? "" : u.imie.trim();
            String nz = u.nazwisko == null ? "" : u.nazwisko.trim();
            String full = (im + " " + nz).trim();
            if (!full.isEmpty()) return full;
            return (u.login != null && !u.login.isBlank()) ? u.login : ("ID " + u.id);
        };

        java.util.function.Function<String, Double> prefWidthForHeader = (header) -> {
            int len = header == null ? 0 : header.length();
            double w = 18 + (len * 7.0) + 24; // padding + ~7px/znak + zapas
            return Math.max(120, Math.min(280, w));
        };

        Runnable rebuildRows = () -> {
            int y = yearBox.getValue();
            int m = monthBox.getValue();
            int days = java.time.YearMonth.of(y, m).lengthOfMonth();

            table.getItems().clear();
            for (int d = 1; d <= days; d++) {
                LocalDate date = LocalDate.of(y, m, d);
                String dayName = date.getDayOfWeek()
                        .getDisplayName(java.time.format.TextStyle.FULL, new java.util.Locale("pl"));

                String label = String.format("%s, %d %s %d",
                        dayName, d,
                        date.getMonth().getDisplayName(java.time.format.TextStyle.FULL, new java.util.Locale("pl")),
                        y
                );
                table.getItems().add(new MonthRow(d, label));
            }
        };

        // ===== liczenie sum godzin =====
        Runnable recalcSums = () -> {
            java.util.Map<Integer, Integer> mins = new java.util.HashMap<>();
            for (UserItem u : staff) mins.put(u.id, 0);

            for (MonthRow r : table.getItems()) {
                for (UserItem u : staff) {
                    String txt = r.cell(u.id).get();
                    int add = parseMinutesFromCell(txt); // masz u siebie
                    mins.put(u.id, mins.get(u.id) + add);
                }
            }

            for (UserItem u : staff) {
                int mm = mins.getOrDefault(u.id, 0);
                double hours = mm / 60.0;
                Label lab = sumLabels.get(u.id);
                if (lab != null) lab.setText(String.format("%s: %.1f", displayName.apply(u), hours));
            }
        };

        // ===== zbuduj kolumny pracowników =====
        Runnable rebuildColumns = () -> {
            // usuń wszystko oprócz “Data”
            table.getColumns().removeIf(col -> col != cDate);

            sumBox.getChildren().setAll(sumTitle);
            sumLabels.clear();

            for (UserItem u : staff) {
                String header = displayName.apply(u); // ✅ imię + nazwisko

                TableColumn<MonthRow, String> col = new TableColumn<>(header);
                col.setCellValueFactory(d -> d.getValue().cell(u.id));

                // ✅ szerokość dopasowana do nazwy
                double pw = prefWidthForHeader.apply(header);
                col.setPrefWidth(pw);
                col.setMinWidth(Math.max(100, pw - 20));
                col.setMaxWidth(Math.max(160, pw + 100));

                // klik w komórkę -> wybór (15 min) + telefon (Twoja implementacja)
                col.setCellFactory(tc -> new SchedulePickCell(u.id, yearBox, monthBox, recalcSums));

                table.getColumns().add(col);

                // ✅ suma też po imię+nazwisko
                Label sumLabel = new Label(header + ": 0.0");
                sumLabels.put(u.id, sumLabel);
                sumBox.getChildren().add(sumLabel);
            }
        };

        // ===== load staff list =====
        Runnable loadStaff = () -> runCmd("USERS_LIST|" + session.getToken(), resp -> {
            staff.clear();

            String[] p = resp.split("\\|", -1);
            if (p.length >= 3 && "OK".equals(p[0]) && "COUNT".equals(p[1])) {
                for (int i = 3; i < p.length; i++) {
                    String[] c = p[i].split(";", -1);
                    int id = Integer.parseInt(c[0]);
                    String login = c.length > 1 ? c[1] : "";
                    String imie = c.length > 2 ? c[2] : "";
                    String nazw = c.length > 3 ? c[3] : "";
                    staff.add(new UserItem(id, login, imie, nazw));
                }

                rebuildColumns.run();
                rebuildRows.run();

                loadMonthData(yearBox.getValue(), monthBox.getValue(), table, staff, recalcSums);
                status.setText("Status: OK (wczytano pracowników)");
            } else {
                status.setText("Status: " + resp);
            }
        });

        btnCreate.setOnAction(e -> {
            int y = yearBox.getValue();
            int m = monthBox.getValue();

            runCmd("SCHEDULE_CREATE|" + session.getToken() + "|" + y + "|" + m, r -> {
                status.setText("Status: " + r);
                btnLoad.fire();
            });
        });

        btnLoad.setOnAction(e -> {
            rebuildRows.run();
            loadMonthData(yearBox.getValue(), monthBox.getValue(), table, staff, recalcSums);
            status.setText("Status: OK (wczytano miesiąc)");
        });

        yearBox.setOnAction(e -> btnLoad.fire());
        monthBox.setOnAction(e -> btnLoad.fire());

        HBox top = new HBox(10,
                new Label("Rok:"), yearBox,
                new Label("Miesiąc:"), monthBox,
                btnCreate, btnLoad,
                status
        );
        top.setAlignment(Pos.CENTER_LEFT);

        BorderPane root = new BorderPane();
        root.setTop(top);
        root.setCenter(table);
        root.setRight(sumBox);

        table.getStyleClass().add("schedule-table");

        loadStaff.run();
        return root;
    }

    private javafx.scene.Node createMagazynView() {
        var root = new javafx.scene.layout.BorderPane();
        root.setPadding(new javafx.geometry.Insets(12));

        // ===== tabela produktów =====
        var table = new javafx.scene.control.TableView<ProductRow>();
        table.setColumnResizePolicy(javafx.scene.control.TableView.CONSTRAINED_RESIZE_POLICY);

        var colId = new javafx.scene.control.TableColumn<ProductRow, Number>("ID");
        colId.setCellValueFactory(c -> c.getValue().idProperty());

        var colName = new javafx.scene.control.TableColumn<ProductRow, String>("Nazwa");
        colName.setCellValueFactory(c -> c.getValue().nazwaProperty());

        var colUnit = new javafx.scene.control.TableColumn<ProductRow, String>("Jednostka");
        colUnit.setCellValueFactory(c -> c.getValue().jednostkaProperty());

        var colStock = new javafx.scene.control.TableColumn<ProductRow, Number>("Stan");
        colStock.setCellValueFactory(c -> c.getValue().stanProperty());

        var colMin = new javafx.scene.control.TableColumn<ProductRow, Number>("Stan min");
        colMin.setCellValueFactory(c -> c.getValue().stanMinProperty());

        var colPrice = new javafx.scene.control.TableColumn<ProductRow, Number>("Cena");
        colPrice.setCellValueFactory(c -> c.getValue().cenaProperty());

        table.getColumns().addAll(colId, colName, colUnit, colStock, colMin, colPrice);

        // ===== historia =====
        var history = new javafx.scene.control.TextArea();
        history.setEditable(false);
        history.setPrefRowCount(8);

        // ===== panel operacji =====
        var typeBox = new javafx.scene.control.ComboBox<String>();
        typeBox.getItems().addAll("IN", "OUT");
        typeBox.setValue("OUT");

        var amountField = new javafx.scene.control.TextField();
        amountField.setPromptText("Ilość (np. 2.5)");

        var descField = new javafx.scene.control.TextField();
        descField.setPromptText("Opis (np. dostawa / zużycie / korekta)");

        var btnMove = new javafx.scene.control.Button("Zapisz ruch");
        var btnRefresh = new javafx.scene.control.Button("Odśwież");

        // tylko menadżer/admin:
        boolean managerPlus = session.getRolaId() <= 2; // 1=ADMIN,2=MENADZER,3=PRACOWNIK (u Ciebie tak było)
        var btnAddProduct = new javafx.scene.control.Button("Dodaj produkt");
        btnAddProduct.setVisible(managerPlus);
        btnAddProduct.setManaged(managerPlus);

        if (managerPlus) {
            typeBox.getItems().add("ADJ");
        }

        var opGrid = new javafx.scene.layout.GridPane();
        opGrid.setHgap(10);
        opGrid.setVgap(10);
        opGrid.add(new javafx.scene.control.Label("Typ:"), 0, 0);
        opGrid.add(typeBox, 1, 0);
        opGrid.add(new javafx.scene.control.Label("Ilość:"), 0, 1);
        opGrid.add(amountField, 1, 1);
        opGrid.add(new javafx.scene.control.Label("Opis:"), 0, 2);
        opGrid.add(descField, 1, 2);

        var buttons = new javafx.scene.layout.HBox(10, btnMove, btnRefresh, btnAddProduct);
        var right = new javafx.scene.layout.VBox(12, new javafx.scene.control.Label("Operacja magazynowa"), opGrid, buttons,
                new javafx.scene.control.Label("Historia (ostatnie ruchy)"), history);
        right.setPrefWidth(420);

        root.setCenter(table);
        root.setRight(right);

        // ===== actions =====
        Runnable loadProducts = () -> runCmd("PRODUCTS_LIST|" + session.getToken(), resp -> {
            // OK|COUNT|n|id;nazwa;jednostka;stan;stan_min;cena|...
            if (resp == null || !resp.startsWith("OK|")) return;

            String[] p = resp.split("\\|", -1);
            if (p.length < 3) return;

            table.getItems().clear();
            for (int i = 3; i < p.length; i++) {
                String[] c = p[i].split(";", -1);
                if (c.length < 6) continue;

                int id = Integer.parseInt(c[0]);
                String nazwa = c[1];
                String jednostka = c[2];
                double stan = Double.parseDouble(c[3]);
                double stanMin = Double.parseDouble(c[4]);
                double cena = Double.parseDouble(c[5]);

                table.getItems().add(new ProductRow(id, nazwa, jednostka, stan, stanMin, cena));
            }
        });

        Runnable loadHistorySelected = () -> {
            var sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) return;

            runCmd("STOCK_HISTORY|" + session.getToken() + "|" + sel.getId() + "|30", resp -> {
                // OK|COUNT|n|data;userId;typ;ilosc;opis|...
                if (resp == null || !resp.startsWith("OK|")) return;
                String[] p = resp.split("\\|", -1);

                StringBuilder sb = new StringBuilder();
                sb.append("Historia dla produktu ID=").append(sel.getId()).append("\n\n");

                for (int i = 3; i < p.length; i++) {
                    String[] c = p[i].split(";", -1);
                    if (c.length < 5) continue;
                    sb.append(c[0]).append(" | user=").append(c[1])
                            .append(" | ").append(c[2])
                            .append(" | ").append(c[3])
                            .append(" | ").append(c[4]).append("\n");
                }
                history.setText(sb.toString());
            });
        };

        btnRefresh.setOnAction(e -> {
            loadProducts.run();
            loadHistorySelected.run();
        });

        table.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> loadHistorySelected.run());

        btnMove.setOnAction(e -> {
            var sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) { history.setText("Wybierz produkt z tabeli."); return; }

            String typ = typeBox.getValue();
            String amountStr = amountField.getText().trim();
            String opis = descField.getText().trim();

            if (amountStr.isEmpty()) { history.setText("Podaj ilość."); return; }

            // proste czyszczenie separatora dziesiętnego
            amountStr = amountStr.replace(",", ".");

            String cmd = "STOCK_MOVE|" + session.getToken() + "|" + sel.getId() + "|" + typ + "|" + amountStr + "|" + opis;
            runCmd(cmd, resp -> {
                history.setText("MOVE RESP: " + resp);
                loadProducts.run();
                loadHistorySelected.run();
            });
        });

        btnAddProduct.setOnAction(e -> openAddProductDialog(loadProducts));

        // start
        loadProducts.run();

        return root;
    }

    private Node panelEksportObecnosci() {
        // rok + miesiąc
        int currentYear = java.time.LocalDate.now().getYear();

        javafx.scene.control.ComboBox<Integer> yearBox = new javafx.scene.control.ComboBox<>();
        for (int y = currentYear - 3; y <= currentYear + 1; y++) yearBox.getItems().add(y);
        yearBox.setValue(currentYear);

        javafx.scene.control.ComboBox<Integer> monthBox = new javafx.scene.control.ComboBox<>();
        for (int m = 1; m <= 12; m++) monthBox.getItems().add(m);
        monthBox.setValue(java.time.LocalDate.now().getMonthValue());

        // lista pracowników
        javafx.scene.control.ComboBox<UserItem> userBox = new javafx.scene.control.ComboBox<>();
        userBox.setPrefWidth(320);

        javafx.scene.control.Button btnLoadUsers = new javafx.scene.control.Button("Odśwież listę");
        javafx.scene.control.Button btnOne = new javafx.scene.control.Button("Generuj dla wybranego");
        javafx.scene.control.Button btnAll = new javafx.scene.control.Button("Generuj dla wszystkich");

        javafx.scene.control.TextArea out = new javafx.scene.control.TextArea();
        out.setEditable(false);
        out.setPrefRowCount(10);

        Runnable loadUsers = () -> runCmd("USERS_LIST|" + session.getToken(), resp -> {
            // OK|COUNT|N|id;login;imie;nazwisko|...
            String[] p = resp.split("\\|", -1);
            if (p.length >= 3 && "OK".equals(p[0]) && "COUNT".equals(p[1])) {
                userBox.getItems().clear();
                for (int i = 3; i < p.length; i++) {
                    String[] c = p[i].split(";", -1);
                    int id = Integer.parseInt(c[0]);
                    String login = c.length > 1 ? c[1] : "";
                    String imie = c.length > 2 ? c[2] : "";
                    String nazw = c.length > 3 ? c[3] : "";
                    userBox.getItems().add(new UserItem(id, login, imie, nazw));
                }
                if (!userBox.getItems().isEmpty()) userBox.getSelectionModel().select(0);
            } else if (resp != null && resp.startsWith("ERR|FORBIDDEN")) {
                out.setText("FORBIDDEN — brak uprawnień menadżera.");
            }
        });

        btnLoadUsers.setOnAction(e -> loadUsers.run());

        btnOne.setOnAction(e -> {
            UserItem u = userBox.getValue();
            if (u == null) { out.setText("Wybierz pracownika."); return; }
            int year = yearBox.getValue();
            int month = monthBox.getValue();

            String cmd = "EXPORT_ATTENDANCE|" + session.getToken() + "|" + u.id + "|" + year + "|" + month;
            runCmd(cmd, resp -> out.setText(resp));
        });

        btnAll.setOnAction(e -> {
            int year = yearBox.getValue();
            int month = monthBox.getValue();
            String cmd = "EXPORT_ATTENDANCE_ALL|" + session.getToken() + "|" + year + "|" + month;
            runCmd(cmd, resp -> out.setText(resp));
        });

        loadUsers.run();

        javafx.scene.layout.GridPane g = new javafx.scene.layout.GridPane();
        g.setHgap(10); g.setVgap(10);

        g.add(new javafx.scene.control.Label("Rok:"), 0, 0); g.add(yearBox, 1, 0);
        g.add(new javafx.scene.control.Label("Miesiąc:"), 2, 0); g.add(monthBox, 3, 0);

        g.add(new javafx.scene.control.Label("Pracownik:"), 0, 1); g.add(userBox, 1, 1, 3, 1);
        g.add(btnLoadUsers, 1, 2);
        g.add(btnOne, 2, 2);
        g.add(btnAll, 3, 2);

        return new javafx.scene.layout.VBox(10, g, out);
    }
    private void openAddProductDialog(Runnable onDoneReload) {
        var dialog = new javafx.stage.Stage();
        dialog.setTitle("Dodaj produkt");
        dialog.initModality(javafx.stage.Modality.APPLICATION_MODAL);

        var name = new javafx.scene.control.TextField();
        var unit = new javafx.scene.control.TextField();
        var stawka = new javafx.scene.control.TextField("0");
        var stanMin = new javafx.scene.control.TextField("0");
        var cena = new javafx.scene.control.TextField("0");
        var out = new javafx.scene.control.Label();

        var grid = new javafx.scene.layout.GridPane();
        grid.setHgap(10); grid.setVgap(10);
        grid.setPadding(new javafx.geometry.Insets(12));

        grid.addRow(0, new javafx.scene.control.Label("Nazwa:"), name);
        grid.addRow(1, new javafx.scene.control.Label("Jednostka:"), unit);
        grid.addRow(2, new javafx.scene.control.Label("Stawka:"), stawka);
        grid.addRow(3, new javafx.scene.control.Label("Stan min:"), stanMin);
        grid.addRow(4, new javafx.scene.control.Label("Cena jedn:"), cena);

        var btn = new javafx.scene.control.Button("Dodaj");
        btn.setOnAction(e -> {
            String n = name.getText().trim();
            String u = unit.getText().trim();
            if (n.isEmpty() || u.isEmpty()) { out.setText("Uzupełnij nazwę i jednostkę."); return; }

            String s1 = stawka.getText().trim().replace(",", ".");
            String s2 = stanMin.getText().trim().replace(",", ".");
            String s3 = cena.getText().trim().replace(",", ".");

            String cmd = "PRODUCT_ADD|" + session.getToken() + "|" + n + "|" + u + "|" + s1 + "|" + s2 + "|" + s3;
            runCmd(cmd, resp -> {
                out.setText(resp);
                if (resp != null && resp.startsWith("OK|")) {
                    onDoneReload.run();
                    dialog.close();
                }
            });
        });

        var root = new javafx.scene.layout.VBox(10, grid, btn, out);
        root.setPadding(new javafx.geometry.Insets(12));
        dialog.setScene(new javafx.scene.Scene(root, 420, 320));
        dialog.showAndWait();
    }

    private static class UserItem {
        final int id;
        final String login;
        final String imie;
        final String nazwisko;

        UserItem(int id, String login, String imie, String nazwisko) {
            this.id = id; this.login = login; this.imie = imie; this.nazwisko = nazwisko;
        }

        @Override public String toString() {
            return String.format("%s (%s %s) [id=%d]", login, imie, nazwisko, id);
        }
    }

    private Node panelGodzinyPracownikow() {
        DatePicker monthPicker = new DatePicker(java.time.LocalDate.now().withDayOfMonth(1));
        Button btn = new Button("Pobierz zestawienie");
        TextArea out = new TextArea();
        out.setEditable(false);
        out.setPrefRowCount(16);

        Runnable load = () -> {
            int year = monthPicker.getValue().getYear();
            int month = monthPicker.getValue().getMonthValue();

            runCmd("USERS_MONTH|" + session.getToken() + "|" + year + "|" + month + "|50", resp -> {
                String[] p = resp.split("\\|", -1);
                if (p.length >= 3 && "OK".equals(p[0]) && "COUNT".equals(p[1])) {
                    int n = Integer.parseInt(p[2]);
                    StringBuilder sb = new StringBuilder();
                    sb.append("Zestawienie godzin (").append(year).append("-").append(String.format("%02d", month)).append(")\n");
                    sb.append("Liczba pracowników: ").append(n).append("\n\n");
                    sb.append("userId | login | imię | nazwisko | godziny\n");
                    sb.append("------------------------------------------\n");

                    for (int i = 3; i < p.length; i++) {
                        String[] c = p[i].split(";", -1);
                        int userId = Integer.parseInt(c[0]);
                        String login = c.length > 1 ? c[1] : "";
                        String imie = c.length > 2 ? c[2] : "";
                        String nazwisko = c.length > 3 ? c[3] : "";
                        int mins = c.length > 4 ? Integer.parseInt(c[4]) : 0;

                        int hh = mins / 60;
                        int mm = mins % 60;

                        sb.append(userId).append(" | ")
                                .append(login).append(" | ")
                                .append(imie).append(" | ")
                                .append(nazwisko).append(" | ")
                                .append(String.format("%d:%02d", hh, mm))
                                .append("\n");
                    }

                    out.setText(sb.toString());
                } else if (resp != null && resp.startsWith("ERR|FORBIDDEN")) {
                    out.setText("Brak uprawnień (FORBIDDEN).");
                }
            });
        };

        btn.setOnAction(e -> load.run());
        load.run();

        HBox top = new HBox(10, new Label("Miesiąc:"), monthPicker, btn);
        top.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        return new VBox(10, top, out);
    }
    private Node panelGrafik() {
        boolean managerPlus = session.getRolaId() <= 2;

        int currentYear = LocalDate.now().getYear();

        ComboBox<Integer> yearBox = new ComboBox<>();
        for (int y = currentYear - 3; y <= currentYear + 2; y++) yearBox.getItems().add(y);
        yearBox.setValue(currentYear);

        ComboBox<Integer> monthBox = new ComboBox<>();
        for (int m = 1; m <= 12; m++) monthBox.getItems().add(m);
        monthBox.setValue(LocalDate.now().getMonthValue());

        Button btnRefresh = new Button("Odśwież");

        // ====== wybór pracownika + "Wszyscy" (tylko podgląd) ======
        ComboBox<UserItem> userBox = new ComboBox<>();
        userBox.setPrefWidth(320);

        UserItem ALL = new UserItem(-1, "Wszyscy", "", "");

        // ====== tabela SINGLE (Dzień/Start/Koniec/Uwagi) ======
        TableView<ScheduleDayRow> tableSingle = new TableView<>();
        tableSingle.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<ScheduleDayRow, Number> cDay = new TableColumn<>("Dzień");
        cDay.setCellValueFactory(d -> d.getValue().dayProperty());

        TableColumn<ScheduleDayRow, String> cStart = new TableColumn<>("Start");
        cStart.setCellValueFactory(d -> d.getValue().startProperty());

        TableColumn<ScheduleDayRow, String> cEnd = new TableColumn<>("Koniec");
        cEnd.setCellValueFactory(d -> d.getValue().endProperty());

        TableColumn<ScheduleDayRow, String> cNote = new TableColumn<>("Uwagi");
        cNote.setCellValueFactory(d -> d.getValue().uwagiProperty());

        tableSingle.getColumns().addAll(cDay, cStart, cEnd, cNote);

        // ====== tabela ALL (Dzień + kolumny użytkowników) ======
        TableView<AllScheduleDayRow> tableAll = new TableView<>();
        tableAll.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<AllScheduleDayRow, Number> cDayAll = new TableColumn<>("Dzień");
        cDayAll.setCellValueFactory(d -> d.getValue().dayProperty());
        tableAll.getColumns().add(cDayAll);

        Label info = new Label();
        info.setStyle("-fx-font-weight: bold;");

        Label msg = new Label();

        // ====== helper: fill days for SINGLE ======
        Runnable fillDaysSingle = () -> {
            int y = yearBox.getValue();
            int m = monthBox.getValue();
            int days = java.time.YearMonth.of(y, m).lengthOfMonth();

            tableSingle.getItems().clear();
            for (int d = 1; d <= days; d++) tableSingle.getItems().add(new ScheduleDayRow(d));
        };

        // ====== helper: fill days for ALL ======
        Runnable fillDaysAll = () -> {
            int y = yearBox.getValue();
            int m = monthBox.getValue();
            int days = java.time.YearMonth.of(y, m).lengthOfMonth();

            tableAll.getItems().clear();
            for (int d = 1; d <= days; d++) tableAll.getItems().add(new AllScheduleDayRow(d));
        };

        // ====== parse SCHEDULE_USER response -> wstaw do SINGLE ======
        java.util.function.Consumer<String> applyRespToSingle = (resp) -> {
            if (resp == null) { msg.setText("Brak odpowiedzi"); return; }
            if (!resp.startsWith("OK|")) { msg.setText("Błąd: " + resp); return; }

            String[] p = resp.split("\\|", -1);

            for (ScheduleDayRow r : tableSingle.getItems()) {
                r.setStart("");
                r.setEnd("");
                r.setUwagi("");
            }

            for (int i = 3; i < p.length; i++) {
                String[] c = p[i].split(";", -1);
                if (c.length < 4) continue;

                int dzien;
                try { dzien = Integer.parseInt(c[0]); } catch (Exception e) { continue; }

                String st = c[1];
                String en = c[2];
                String uw = c[3];

                int idx = dzien - 1;
                if (idx >= 0 && idx < tableSingle.getItems().size()) {
                    ScheduleDayRow r = tableSingle.getItems().get(idx);
                    r.setStart(st);
                    r.setEnd(en);
                    r.setUwagi(uw);
                }
            }

            msg.setText("");
        };

        // ====== zbuduj dynamiczne kolumny w ALL ======
        java.util.function.Consumer<java.util.List<UserItem>> rebuildAllColumns = (users) -> {
            tableAll.getColumns().clear();
            tableAll.getColumns().add(cDayAll);

            for (UserItem u : users) {
                TableColumn<AllScheduleDayRow, String> col = new TableColumn<>(u.imie + " " + u.nazwisko);
                col.setCellValueFactory(cd -> cd.getValue().cellProperty(u.id));
                col.setMinWidth(90);
                tableAll.getColumns().add(col);
            }
        };

        // ====== wstaw dane użytkownika do ALL (na bazie SCHEDULE_USER) ======
        java.util.function.BiConsumer<Integer, String> applyRespToAllForUser = (userId, resp) -> {
            if (resp == null || !resp.startsWith("OK|")) return;

            String[] p = resp.split("\\|", -1);

            for (int i = 3; i < p.length; i++) {
                String[] c = p[i].split(";", -1);
                if (c.length < 4) continue;

                int dzien;
                try { dzien = Integer.parseInt(c[0]); } catch (Exception e) { continue; }

                String st = c[1];
                String en = c[2];
                String uw = c[3];

                String cell = "";
                if (!st.isEmpty() && !en.isEmpty()) cell = st + "-" + en;
                if (!uw.isEmpty()) cell = cell.isEmpty() ? "(" + uw + ")" : (cell + " (" + uw + ")");

                int idx = dzien - 1;
                if (idx >= 0 && idx < tableAll.getItems().size()) {
                    tableAll.getItems().get(idx).setCell(userId, cell);
                }
            }
        };

        // ====== załaduj USERS_LIST ======
        Runnable loadUsers = () -> {
            if (!managerPlus) {
                // zwykły pracownik: tylko "ja" (bez Wszyscy)
                // Jeśli masz session.getUserId() / getLogin() itd. -> podstaw tutaj.
                // Minimalnie: zostaw pustą listę i ustaw podgląd "Mój grafik" w refresh() przez SCHEDULE_MY.
                userBox.getItems().clear();
                userBox.getItems().add(new UserItem(session.getUserId(), "Ja", "", ""));
                userBox.getSelectionModel().select(0);
                userBox.setDisable(true);
                return;
            }

            runCmd("USERS_LIST|" + session.getToken(), resp -> {
                String[] p = resp.split("\\|", -1);
                if (p.length >= 3 && "OK".equals(p[0]) && "COUNT".equals(p[1])) {
                    userBox.getItems().clear();
                    userBox.getItems().add(ALL); // <--- NAJWAŻNIEJSZE

                    for (int i = 3; i < p.length; i++) {
                        String[] c = p[i].split(";", -1);
                        int id = Integer.parseInt(c[0]);
                        String login = c.length > 1 ? c[1] : "";
                        String imie  = c.length > 2 ? c[2] : "";
                        String nazw  = c.length > 3 ? c[3] : "";
                        userBox.getItems().add(new UserItem(id, login, imie, nazw));
                    }

                    userBox.getSelectionModel().select(0); // domyślnie "Wszyscy"
                } else {
                    msg.setText("Błąd USERS_LIST: " + resp);
                }
            });
        };

        // ====== refresh (switch: single vs all) ======
        Runnable refresh = () -> {
            int y = yearBox.getValue();
            int m = monthBox.getValue();

            UserItem sel = userBox.getValue();

            // jeśli nie managerPlus i nie masz userBox uzupełnionego, to fallback na SCHEDULE_MY
            if (!managerPlus && (sel == null || sel.id <= 0)) {
                fillDaysSingle.run();
                info.setText("Podgląd: Twój grafik (" + y + "-" + String.format("%02d", m) + ")");
                runCmd("SCHEDULE_MY|" + session.getToken() + "|" + y + "|" + m, applyRespToSingle::accept);
                return;
            }

            // --- Wszyscy ---
            if (managerPlus && sel != null && sel.id == -1) {
                // pokaż tabelę ALL
                fillDaysAll.run();

                // zbuduj listę userów bez "Wszyscy"
                java.util.List<UserItem> users = new java.util.ArrayList<>();
                for (UserItem u : userBox.getItems()) {
                    if (u != null && u.id > 0) users.add(u);
                }

                rebuildAllColumns.accept(users);

                info.setText("Podgląd: Wszyscy (" + y + "-" + String.format("%02d", m) + ")");
                msg.setText("Ładowanie grafiku dla wszystkich...");

                // wyczyść komórki
                for (AllScheduleDayRow r : tableAll.getItems()) {
                    for (UserItem u : users) r.setCell(u.id, "");
                }

                // pobierz SCHEDULE_USER dla każdego usera i wypełnij macierz
                java.util.concurrent.atomic.AtomicInteger pending = new java.util.concurrent.atomic.AtomicInteger(users.size());

                for (UserItem u : users) {
                    String cmd = "SCHEDULE_USER|" + session.getToken() + "|" + u.id + "|" + y + "|" + m;
                    runCmd(cmd, r -> {
                        applyRespToAllForUser.accept(u.id, r);

                        if (pending.decrementAndGet() == 0) {
                            msg.setText("");
                        }
                    });
                }

                return;
            }

            // --- Pojedynczy użytkownik ---
            if (sel == null) {
                msg.setText("Wybierz pracownika.");
                return;
            }

            fillDaysSingle.run();
            info.setText("Podgląd: grafik " + sel.login + " (" + y + "-" + String.format("%02d", m) + ")");
            runCmd("SCHEDULE_USER|" + session.getToken() + "|" + sel.id + "|" + y + "|" + m, applyRespToSingle::accept);
        };

        // ====== UI events ======
        btnRefresh.setOnAction(e -> refresh.run());
        yearBox.setOnAction(e -> refresh.run());
        monthBox.setOnAction(e -> refresh.run());
        userBox.setOnAction(e -> refresh.run());

        // ====== Layout ======
        HBox top = new HBox(10,
                new Label("Rok:"), yearBox,
                new Label("Miesiąc:"), monthBox,
                new Label("Pracownik:"), userBox,
                btnRefresh
        );
        top.setAlignment(Pos.CENTER_LEFT);

        // centrum: przełączanie tabeli single/all
        StackPane center = new StackPane(tableSingle, tableAll);
        tableSingle.setVisible(true);
        tableAll.setVisible(false);

        // kontrola widoczności tabeli na podstawie wyboru
        userBox.valueProperty().addListener((obs, o, sel) -> {
            boolean all = managerPlus && sel != null && sel.id == -1;
            tableSingle.setVisible(!all);
            tableAll.setVisible(all);
        });

        BorderPane root = new BorderPane();
        root.setTop(new VBox(8, top, info));
        root.setCenter(center);
        root.setBottom(new VBox(6, msg));

        // ====== start ======
        loadUsers.run();

        // po wczytaniu userów odśwież (małe opóźnienie)
        javafx.animation.PauseTransition pt = new javafx.animation.PauseTransition(javafx.util.Duration.millis(150));
        pt.setOnFinished(e -> refresh.run());
        pt.play();

        return root;
    }


    private Node panelStatystykiGodzin() {
        Label sumLabel = new Label("Suma w miesiącu: ...");
        sumLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");

        // Rok: obecny i +/- 3 lata
        int currentYear = java.time.LocalDate.now().getYear();
        ComboBox<Integer> yearBox = new ComboBox<>();
        for (int y = currentYear - 3; y <= currentYear + 1; y++) yearBox.getItems().add(y);
        yearBox.setValue(currentYear);

        // Miesiąc 1-12
        ComboBox<Integer> monthBox = new ComboBox<>();
        for (int m = 1; m <= 12; m++) monthBox.getItems().add(m);
        monthBox.setValue(java.time.LocalDate.now().getMonthValue());

        Button btnLoad = new Button("Pobierz");

        TextArea list = new TextArea();
        list.setEditable(false);
        list.setPrefRowCount(16);

        Runnable loadAll = () -> {
            int year = yearBox.getValue();
            int month = monthBox.getValue();

            // suma
            runCmd("MY_MONTH|" + session.getToken() + "|" + year + "|" + month, resp -> {
                String[] p = resp.split("\\|", -1);
                if (p.length >= 3 && "OK".equals(p[0]) && "MINUTES".equals(p[1])) {
                    int mins = Integer.parseInt(p[2]);
                    int hh = mins / 60;
                    int mm = mins % 60;
                    sumLabel.setText(String.format("Suma w miesiącu: %d:%02d (hh:mm) | %d min", hh, mm, mins));
                }
            });

            // lista zmian z tego miesiąca
            runCmd("MY_SHIFTS_MONTH|" + session.getToken() + "|" + year + "|" + month, resp -> {
                String[] p = resp.split("\\|", -1);
                if (p.length >= 3 && "OK".equals(p[0]) && "COUNT".equals(p[1])) {
                    int n = Integer.parseInt(p[2]);
                    StringBuilder sb = new StringBuilder();
                    sb.append("Zmiany w miesiącu: ").append(year).append("-").append(String.format("%02d", month)).append("\n");
                    sb.append("Liczba zmian: ").append(n).append("\n\n");

                    for (int i = 3; i < p.length; i++) {
                        String[] cols = p[i].split(";", -1);
                        String start = cols.length > 0 ? cols[0] : "";
                        String koniec = cols.length > 1 ? cols[1] : "";
                        String min = cols.length > 2 ? cols[2] : "";
                        String status = cols.length > 3 ? cols[3] : "";

                        sb.append(start).append(" -> ").append(koniec)
                                .append(" | ").append(min).append(" min")
                                .append(" | ").append(status)
                                .append("\n");
                    }
                    list.setText(sb.toString());
                }
            });
        };

        btnLoad.setOnAction(e -> loadAll.run());

        // auto odświeżenie po zmianie miesiąca
        yearBox.setOnAction(e -> loadAll.run());
        monthBox.setOnAction(e -> loadAll.run());

        loadAll.run();

        HBox top = new HBox(10,
                new Label("Rok:"), yearBox,
                new Label("Miesiąc:"), monthBox,
                btnLoad
        );
        top.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        return new VBox(10, top, sumLabel, list);
    }


    private Node panelZamkniecieDnia() {
        DatePicker date = new DatePicker(LocalDate.now());
        TextField cash = new TextField("0.00");
        TextField terminal = new TextField("0.00");
        TextField obrot = new TextField("0.00");
        TextField uwagi = new TextField("");

        Label roznicaLabel = new Label("Różnica: 0.00");
        roznicaLabel.setStyle("-fx-font-weight: bold;");

        Runnable recalc = () -> {
            try {
                double c = Double.parseDouble(cash.getText().trim().replace(",", "."));
                double t = Double.parseDouble(terminal.getText().trim().replace(",", "."));
                double o = Double.parseDouble(obrot.getText().trim().replace(",", "."));

                // ✅ Twoja definicja:
                double diff = c + t - o;

                roznicaLabel.setText(String.format("Różnica: %.2f (gotówka + terminal - obrót)", diff));

                // ✅ Kolory:
                // zielony gdy na plus, inaczej czerwony
                if (diff > 0.01) {
                    roznicaLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: green;");
                } else {
                    roznicaLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: darkred;");
                }
            } catch (Exception ex) {
                roznicaLabel.setText("Różnica: (błędne liczby)");
                roznicaLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: darkred;");
            }
        };

        cash.textProperty().addListener((a,b,c) -> recalc.run());
        terminal.textProperty().addListener((a,b,c) -> recalc.run());
        obrot.textProperty().addListener((a,b,c) -> recalc.run());
        recalc.run();

        Button close = new Button("Zamknij dzień");

        close.setOnAction(e -> {
            String cmd = "CLOSE_DAY|" + session.getToken()
                    + "|" + date.getValue()
                    + "|" + cash.getText().trim().replace(",", ".")
                    + "|" + terminal.getText().trim().replace(",", ".")
                    + "|" + obrot.getText().trim().replace(",", ".")
                    + "|" + uwagi.getText();
            runCmd(cmd, null);
        });

        GridPane g = new GridPane();
        g.setHgap(10);
        g.setVgap(10);

        g.add(new Label("Data:"), 0, 0); g.add(date, 1, 0);
        g.add(new Label("Gotówka koniec:"), 0, 1); g.add(cash, 1, 1);
        g.add(new Label("Terminal raport:"), 0, 2); g.add(terminal, 1, 2);
        g.add(new Label("Obrót:"), 0, 3); g.add(obrot, 1, 3);
        g.add(roznicaLabel, 1, 4);
        g.add(new Label("Uwagi:"), 0, 5); g.add(uwagi, 1, 5);
        g.add(close, 1, 6);

        return new VBox(10, new Label("Zamknięcie dnia + raport (zapisuje obrót i różnicę):"), g);
    }
    private Node createLeaveView() {
        boolean managerPlus = session.getRolaId() <= 2;

        var tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        // ===== TAB: MOJE =====
        var myTab = new Tab("Moje wnioski");

        var yearBox = new ComboBox<Integer>();
        var monthBox = new ComboBox<Integer>();
        for (int y = 2024; y <= 2030; y++) yearBox.getItems().add(y);
        for (int m = 1; m <= 12; m++) monthBox.getItems().add(m);
        var now = java.time.LocalDate.now();
        yearBox.setValue(now.getYear());
        monthBox.setValue(now.getMonthValue());

        var btnMyRefresh = new Button("Odśwież");
        var myTop = new HBox(10, new Label("Rok:"), yearBox, new Label("Miesiąc:"), monthBox, btnMyRefresh);
        myTop.setPadding(new Insets(10));

        var myTable = new TableView<LeaveMyRow>();
        myTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        var cId = new TableColumn<LeaveMyRow, Number>("ID");
        cId.setCellValueFactory(d -> new javafx.beans.property.SimpleIntegerProperty(d.getValue().id()));
        var cOd = new TableColumn<LeaveMyRow, String>("Od");
        cOd.setCellValueFactory(d -> new javafx.beans.property.SimpleStringProperty(d.getValue().od()));
        var cDo = new TableColumn<LeaveMyRow, String>("Do");
        cDo.setCellValueFactory(d -> new javafx.beans.property.SimpleStringProperty(d.getValue().to()));
        var cTyp = new TableColumn<LeaveMyRow, String>("Typ");
        cTyp.setCellValueFactory(d -> new javafx.beans.property.SimpleStringProperty(d.getValue().typ()));
        var cStatus = new TableColumn<LeaveMyRow, String>("Status");
        cStatus.setCellValueFactory(d -> new javafx.beans.property.SimpleStringProperty(d.getValue().status()));
        var cRoz = new TableColumn<LeaveMyRow, String>("Rozpatrzony");
        cRoz.setCellValueFactory(d -> new javafx.beans.property.SimpleStringProperty(d.getValue().rozpatrzonyAt()));
        var cPow = new TableColumn<LeaveMyRow, String>("Powód odrzucenia");
        cPow.setCellValueFactory(d -> new javafx.beans.property.SimpleStringProperty(d.getValue().powod()));

        myTable.getColumns().addAll(cId, cOd, cDo, cTyp, cStatus, cRoz, cPow);

        // ===== formularz złożenia =====
        var dpOd = new DatePicker();
        var dpDo = new DatePicker();
        var typBox = new ComboBox<String>();
        typBox.getItems().addAll("URLOP", "NIEDOSTEPNOSC");
        typBox.setValue("URLOP");

        var btnSend = new Button("Wyślij wniosek");
        var myMsg = new Label();

        var form = new GridPane();
        form.setHgap(10); form.setVgap(10);
        form.addRow(0, new Label("Od:"), dpOd, new Label("Do:"), dpDo);
        form.addRow(1, new Label("Typ:"), typBox, btnSend);
        form.setPadding(new Insets(10));
        var formBox = new VBox(6, new Separator(), new Label("Złóż wniosek"), form, myMsg);

        var myRoot = new BorderPane();
        myRoot.setTop(myTop);
        myRoot.setCenter(myTable);
        myRoot.setBottom(formBox);

        Runnable loadMy = () -> {
            int y = yearBox.getValue();
            int m = monthBox.getValue();
            String cmd = "LEAVE_MY|" + session.getToken() + "|" + y + "|" + m;
            runCmd(cmd, resp -> {
                if (resp == null || !resp.startsWith("OK|")) { myMsg.setText("Błąd: " + resp); return; }
                myTable.getItems().clear();
                String[] p = resp.split("\\|", -1);
                for (int i = 3; i < p.length; i++) {
                    String[] c = p[i].split(";", -1);
                    if (c.length < 7) continue;
                    myTable.getItems().add(new LeaveMyRow(
                            Integer.parseInt(c[0]),
                            c[1], c[2], c[3], c[4],
                            c[5],
                            c[6]
                    ));
                }
                myMsg.setText("");
            });
        };

        btnMyRefresh.setOnAction(e -> loadMy.run());
        yearBox.setOnAction(e -> loadMy.run());
        monthBox.setOnAction(e -> loadMy.run());

        btnSend.setOnAction(e -> {
            if (dpOd.getValue() == null || dpDo.getValue() == null) {
                myMsg.setText("Uzupełnij daty.");
                return;
            }
            String cmd = "LEAVE_REQUEST|" + session.getToken()
                    + "|" + dpOd.getValue()
                    + "|" + dpDo.getValue()
                    + "|" + typBox.getValue();
            runCmd(cmd, resp -> {
                myMsg.setText(resp);
                loadMy.run();
            });
        });

        myTab.setContent(myRoot);
        tabs.getTabs().add(myTab);

        // ===== TAB: PENDING (tylko menadżer/admin) =====
        if (managerPlus) {
            var pendTab = new Tab("Do rozpatrzenia");

            var py = new ComboBox<Integer>();
            var pm = new ComboBox<Integer>();
            for (int y = 2024; y <= 2030; y++) py.getItems().add(y);
            for (int mm = 1; mm <= 12; mm++) pm.getItems().add(mm);
            py.setValue(now.getYear());
            pm.setValue(now.getMonthValue());

            var typeFilter = new ComboBox<String>();
            typeFilter.getItems().addAll("ALL", "URLOP", "NIEDOSTEPNOSC");
            typeFilter.setValue("ALL");

            var pracownikField = new TextField("0");
            pracownikField.setPrefWidth(80);

            var btnPendRefresh = new Button("Odśwież");

            var top = new HBox(10,
                    new Label("Rok:"), py,
                    new Label("Miesiąc:"), pm,
                    new Label("Typ:"), typeFilter,
                    new Label("Pracownik ID (0=wszyscy):"), pracownikField,
                    btnPendRefresh
            );
            top.setPadding(new Insets(10));

            var pendTable = new TableView<LeavePendingRow>();
            pendTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

            var pcId = new TableColumn<LeavePendingRow, Number>("ID");
            pcId.setCellValueFactory(d -> new javafx.beans.property.SimpleIntegerProperty(d.getValue().id()));
            var pcPr = new TableColumn<LeavePendingRow, Number>("Pracownik");
            pcPr.setCellValueFactory(d -> new javafx.beans.property.SimpleIntegerProperty(d.getValue().pracownikId()));
            var pcOd2 = new TableColumn<LeavePendingRow, String>("Od");
            pcOd2.setCellValueFactory(d -> new javafx.beans.property.SimpleStringProperty(d.getValue().od()));
            var pcDo2 = new TableColumn<LeavePendingRow, String>("Do");
            pcDo2.setCellValueFactory(d -> new javafx.beans.property.SimpleStringProperty(d.getValue().to()));
            var pcTyp2 = new TableColumn<LeavePendingRow, String>("Typ");
            pcTyp2.setCellValueFactory(d -> new javafx.beans.property.SimpleStringProperty(d.getValue().typ()));
            var pcAt = new TableColumn<LeavePendingRow, String>("Utworzony");
            pcAt.setCellValueFactory(d -> new javafx.beans.property.SimpleStringProperty(d.getValue().utworzonyAt()));

            pendTable.getColumns().addAll(pcId, pcPr, pcOd2, pcDo2, pcTyp2, pcAt);

            var rejectReason = new TextField();
            rejectReason.setPromptText("Powód odrzucenia");

            var btnApprove = new Button("Zatwierdź");
            var btnReject = new Button("Odrzuć");
            var msg = new Label();

            var actions = new HBox(10, btnApprove, btnReject, rejectReason);
            actions.setPadding(new Insets(10));

            var root = new BorderPane();
            root.setTop(top);
            root.setCenter(pendTable);
            root.setBottom(new VBox(6, actions, msg));

            Runnable loadPending = () -> {
                int y = py.getValue();
                int m = pm.getValue();
                String typ = typeFilter.getValue();
                String pid = pracownikField.getText().trim();
                if (pid.isEmpty()) pid = "0";

                String cmd = "LEAVE_PENDING|" + session.getToken() + "|" + y + "|" + m + "|" + typ + "|" + pid;
                runCmd(cmd, resp -> {
                    if (resp == null || !resp.startsWith("OK|")) { msg.setText("Błąd: " + resp); return; }
                    pendTable.getItems().clear();
                    String[] p = resp.split("\\|", -1);
                    for (int i = 3; i < p.length; i++) {
                        String[] c = p[i].split(";", -1);
                        if (c.length < 7) continue;
                        pendTable.getItems().add(new LeavePendingRow(
                                Integer.parseInt(c[0]),
                                Integer.parseInt(c[1]),
                                c[2], c[3], c[4], c[6]
                        ));
                    }
                    msg.setText("");
                });
            };

            btnPendRefresh.setOnAction(e -> loadPending.run());

            btnApprove.setOnAction(e -> {
                var sel = pendTable.getSelectionModel().getSelectedItem();
                if (sel == null) { msg.setText("Wybierz wniosek."); return; }

                String cmd = "LEAVE_DECIDE|" + session.getToken() + "|" + sel.id() + "|APPROVED|";
                runCmd(cmd, resp -> {
                    msg.setText(resp);
                    loadPending.run();
                });
            });

            btnReject.setOnAction(e -> {
                var sel = pendTable.getSelectionModel().getSelectedItem();
                if (sel == null) { msg.setText("Wybierz wniosek."); return; }

                String reason = rejectReason.getText().trim();
                if (reason.isEmpty()) reason = "Brak";

                reason = reason.replace("|", " ");
                String cmd = "LEAVE_DECIDE|" + session.getToken() + "|" + sel.id() + "|REJECTED|" + reason;

                runCmd(cmd, resp -> {
                    msg.setText(resp);
                    loadPending.run();
                });
            });

            loadPending.run();
            pendTab.setContent(root);
            tabs.getTabs().add(pendTab);
        }

        loadMy.run();
        return tabs;
    }


    private Node panelPlaceholder() {
        return new Label("Ten moduł podepniemy jako następny (DAO + komendy socket + GUI).");
    }

    // =======================
    // SOCKET helper
    // =======================

    private void runCmd(String cmd, java.util.function.Consumer<String> afterOk) {
        append(">> " + cmd);

        Task<String> task = new Task<>() {
            @Override
            protected String call() throws Exception {
                return client.request(cmd);
            }
        };

        task.setOnSucceeded(ev -> {
            String resp = task.getValue();
            append("<< " + resp);
            if (afterOk != null && resp != null && resp.startsWith("OK|")) {
                afterOk.accept(resp);
            }
        });

        task.setOnFailed(ev -> append("!! ERROR: " + task.getException().getMessage()));

        new Thread(task).start();
    }
    public static class ProductRow {
        private final javafx.beans.property.IntegerProperty id = new javafx.beans.property.SimpleIntegerProperty();
        private final javafx.beans.property.StringProperty nazwa = new javafx.beans.property.SimpleStringProperty();
        private final javafx.beans.property.StringProperty jednostka = new javafx.beans.property.SimpleStringProperty();
        private final javafx.beans.property.DoubleProperty stan = new javafx.beans.property.SimpleDoubleProperty();
        private final javafx.beans.property.DoubleProperty stanMin = new javafx.beans.property.SimpleDoubleProperty();
        private final javafx.beans.property.DoubleProperty cena = new javafx.beans.property.SimpleDoubleProperty();

        public ProductRow(int id, String nazwa, String jednostka, double stan, double stanMin, double cena) {
            this.id.set(id);
            this.nazwa.set(nazwa);
            this.jednostka.set(jednostka);
            this.stan.set(stan);
            this.stanMin.set(stanMin);
            this.cena.set(cena);
        }

        public int getId() { return id.get(); }
        public javafx.beans.property.IntegerProperty idProperty() { return id; }
        public javafx.beans.property.StringProperty nazwaProperty() { return nazwa; }
        public javafx.beans.property.StringProperty jednostkaProperty() { return jednostka; }
        public javafx.beans.property.DoubleProperty stanProperty() { return stan; }
        public javafx.beans.property.DoubleProperty stanMinProperty() { return stanMin; }
        public javafx.beans.property.DoubleProperty cenaProperty() { return cena; }
    }

    private void append(String line) {
        logArea.appendText(line + "\n");
    }
    public record LeaveMyRow(
            int id, String od, String to, String typ, String status, String rozpatrzonyAt, String powod
    ) {}

    public record LeavePendingRow(
            int id, int pracownikId, String od, String to, String typ, String utworzonyAt
    ) {}
    public static class ScheduleDayRow {
        private final javafx.beans.property.IntegerProperty day = new javafx.beans.property.SimpleIntegerProperty();
        private final javafx.beans.property.StringProperty start = new javafx.beans.property.SimpleStringProperty("");
        private final javafx.beans.property.StringProperty end = new javafx.beans.property.SimpleStringProperty("");
        private final javafx.beans.property.StringProperty uwagi = new javafx.beans.property.SimpleStringProperty("");

        public ScheduleDayRow(int day) {
            this.day.set(day);
        }

        public int getDay() { return day.get(); }
        public javafx.beans.property.IntegerProperty dayProperty() { return day; }

        public javafx.beans.property.StringProperty startProperty() { return start; }
        public javafx.beans.property.StringProperty endProperty() { return end; }
        public javafx.beans.property.StringProperty uwagiProperty() { return uwagi; }

        public void setStart(String v) { start.set(v == null ? "" : v); }
        public void setEnd(String v) { end.set(v == null ? "" : v); }
        public void setUwagi(String v) { uwagi.set(v == null ? "" : v); }
    }
    public static class MonthRow {
        private final javafx.beans.property.IntegerProperty day = new javafx.beans.property.SimpleIntegerProperty();
        private final javafx.beans.property.StringProperty dateLabel = new javafx.beans.property.SimpleStringProperty();

        // userId -> komórka tekstowa
        private final java.util.Map<Integer, javafx.beans.property.StringProperty> cells = new java.util.HashMap<>();

        public MonthRow(int day, String dateLabel) {
            this.day.set(day);
            this.dateLabel.set(dateLabel);
        }

        public int getDay() { return day.get(); }
        public javafx.beans.property.IntegerProperty dayProperty() { return day; }

        public javafx.beans.property.StringProperty dateLabelProperty() { return dateLabel; }

        public javafx.beans.property.StringProperty cell(int userId) {
            return cells.computeIfAbsent(userId, k -> new javafx.beans.property.SimpleStringProperty(""));
        }
    }
    private static int parseMinutesFromCell(String txt) {
        if (txt == null) return 0;
        txt = txt.trim();
        if (txt.isEmpty()) return 0;

        // obsłuż np. "telefon-23:30" -> 0 (bo brak startu)
        // obsłuż "11:30-23:30" -> licz
        String[] se = parseStartEnd(txt);
        if (se == null) return 0;

        java.time.LocalTime a = java.time.LocalTime.parse(se[0]);
        java.time.LocalTime b = java.time.LocalTime.parse(se[1]);

        int mins = (int) java.time.Duration.between(a, b).toMinutes();
        if (mins < 0) mins += 24 * 60; // gdyby ktoś zrobił przez północ
        return mins;
    }

    private static String[] parseStartEnd(String txt) {
        // wymagamy "HH:mm-HH:mm"
        txt = txt.trim();
        String[] parts = txt.split("-", 2);
        if (parts.length != 2) return null;
        String st = parts[0].trim();
        String en = parts[1].trim();

        try {
            java.time.LocalTime.parse(st);
            java.time.LocalTime.parse(en);
            return new String[]{st, en};
        } catch (Exception e) {
            return null;
        }
    }

    private void loadMonthData(int year, int month, TableView<MonthRow> table, List<UserItem> staff, Runnable recalc) {
        // OK|COUNT|n|userId;day;start;end;uwagi|...
        runCmd("SCHEDULE_MONTH|" + session.getToken() + "|" + year + "|" + month, resp -> {
            if (resp == null || !resp.startsWith("OK|")) return;

            // wyczyść
            for (MonthRow r : table.getItems()) {
                for (UserItem u : staff) r.cell(u.id).set("");
            }

            String[] p = resp.split("\\|", -1);
            for (int i = 3; i < p.length; i++) {
                String[] c = p[i].split(";", -1);
                if (c.length < 5) continue;

                int userId = Integer.parseInt(c[0]);
                int day = Integer.parseInt(c[1]);
                String st = c[2];
                String en = c[3];

                for (MonthRow r : table.getItems()) {
                    if (r.getDay() == day) {
                        r.cell(userId).set(st + "-" + en);
                        break;
                    }
                }
            }

            recalc.run();
        });
    }
    private static final Pattern TIME_PATTERN = Pattern.compile("(\\d{2}:\\d{2})");

    private static List<String> buildQuarterHours() {
        List<String> out = new ArrayList<>();
        for (int h = 0; h < 24; h++) {
            for (int m = 0; m < 60; m += 15) {
                out.add(String.format("%02d:%02d", h, m));
            }
        }
        return out;
    }

    /** Wyciąga 2 czasy z tekstu (działa też gdy masz prefix np. "telefon 10:00-18:00") */
    private static String[] extractStartEnd(String txt) {
        if (txt == null) return null;
        Matcher m = TIME_PATTERN.matcher(txt);
        String a = null, b = null;
        if (m.find()) a = m.group(1);
        if (m.find()) b = m.group(1);
        if (a == null || b == null) return null;
        return new String[]{a, b};
    }

    private static int minutesFromCell(String txt) {
        String[] se = extractStartEnd(txt);
        if (se == null) return 0;

        var start = java.time.LocalTime.parse(se[0]);
        var end   = java.time.LocalTime.parse(se[1]);

        int mins = (int) java.time.Duration.between(start, end).toMinutes();
        if (mins < 0) mins += 24 * 60; // gdyby ktoś zrobił przez północ
        return mins;
    }
    private class SchedulePickCell extends TableCell<MonthRow, String> {
        private final int userId;
        private final ComboBox<Integer> yearBox;
        private final ComboBox<Integer> monthBox;
        private final Runnable recalcSums;

        SchedulePickCell(int userId, ComboBox<Integer> yearBox, ComboBox<Integer> monthBox, Runnable recalcSums) {
            this.userId = userId;
            this.yearBox = yearBox;
            this.monthBox = monthBox;
            this.recalcSums = recalcSums;

            setOnMouseClicked(ev -> {
                if (ev.getClickCount() == 2 && !isEmpty()) {
                    openDialog();
                }
            });
        }

        @Override
        protected void updateItem(String item, boolean empty) {
            super.updateItem(item, empty);
            setText(empty ? null : item);
        }

        private void openDialog() {
            MonthRow row = getTableRow() != null ? (MonthRow) getTableRow().getItem() : null;
            if (row == null) return;

            int y = yearBox.getValue();
            int m = monthBox.getValue();
            int day = row.getDay();

            List<String> times = buildQuarterHours();

            // domyślne wartości z komórki
            String current = row.cell(userId).get();
            String[] se = extractStartEnd(current);

            ComboBox<String> cbStart = new ComboBox<>();
            cbStart.getItems().addAll(times);
            cbStart.setValue(se != null ? se[0] : "10:00");

            ComboBox<String> cbEnd = new ComboBox<>();
            cbEnd.getItems().addAll(times);
            cbEnd.setValue(se != null ? se[1] : "18:00");

            CheckBox telefon = new CheckBox("Telefon (dyżur)");
            telefon.setSelected(current != null && current.toLowerCase().startsWith("telefon"));

            Label msg = new Label("");

            Button save = new Button("Zapisz");
            Button clear = new Button("Wyczyść dzień");
            Button cancel = new Button("Anuluj");

            GridPane g = new GridPane();
            g.setHgap(10); g.setVgap(10);
            g.addRow(0, new Label("Start:"), cbStart);
            g.addRow(1, new Label("Koniec:"), cbEnd);
            g.addRow(2, telefon);

            HBox buttons = new HBox(10, save, clear, cancel);

            VBox root = new VBox(10, g, buttons, msg);
            root.setPadding(new Insets(12));

            Stage dialog = new Stage();
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle("Ustaw zmianę (dzień " + day + ")");
            dialog.setScene(new Scene(root, 320, 200));

            save.setOnAction(e -> {
                String st = cbStart.getValue();
                String en = cbEnd.getValue();
                if (st == null || en == null) {
                    msg.setText("Wybierz start i koniec.");
                    return;
                }

                String uwagi = telefon.isSelected() ? "telefon" : "";
                String display = (telefon.isSelected() ? "telefon " : "") + st + "-" + en;

                String cmd = "SCHEDULE_SET|" + session.getToken()
                        + "|" + userId + "|" + y + "|" + m + "|" + day
                        + "|" + st + "|" + en + "|" + uwagi;

                runCmd(cmd, resp -> {
                    row.cell(userId).set(display);
                    recalcSums.run();
                    dialog.close();
                });
            });

            clear.setOnAction(e -> {
                String cmd = "SCHEDULE_CLEAR|" + session.getToken()
                        + "|" + userId + "|" + y + "|" + m + "|" + day;

                runCmd(cmd, resp -> {
                    row.cell(userId).set("");
                    recalcSums.run();
                    dialog.close();
                });
            });

            cancel.setOnAction(e -> dialog.close());

            dialog.showAndWait();
        }
    }
    public static class AllScheduleDayRow {
        private final javafx.beans.property.IntegerProperty day = new javafx.beans.property.SimpleIntegerProperty();
        private final java.util.Map<Integer, javafx.beans.property.StringProperty> cells = new java.util.HashMap<>();

        public AllScheduleDayRow(int day) { this.day.set(day); }

        public int getDay() { return day.get(); }
        public javafx.beans.property.IntegerProperty dayProperty() { return day; }

        public javafx.beans.property.StringProperty cellProperty(int userId) {
            return cells.computeIfAbsent(userId, k -> new javafx.beans.property.SimpleStringProperty(""));
        }

        public void setCell(int userId, String value) {
            cellProperty(userId).set(value == null ? "" : value);
        }
    }
    private Node createFakturyView() {
        boolean managerPlus = session.getRolaId() <= 2;

        var root = new BorderPane();
        root.setPadding(new Insets(12));

        // ===== tabela =====
        var table = new TableView<FakturaRow>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        var cId = new TableColumn<FakturaRow, Number>("ID");
        cId.setCellValueFactory(c -> c.getValue().idProperty());

        var cNumer = new TableColumn<FakturaRow, String>("Numer");
        cNumer.setCellValueFactory(c -> c.getValue().numerProperty());

        var cData = new TableColumn<FakturaRow, String>("Data");
        cData.setCellValueFactory(c -> c.getValue().dataProperty());

        var cKontr = new TableColumn<FakturaRow, String>("Kontrahent");
        cKontr.setCellValueFactory(c -> c.getValue().kontrahentProperty());

        var cNetto = new TableColumn<FakturaRow, Number>("Netto");
        cNetto.setCellValueFactory(c -> c.getValue().nettoProperty());

        var cVat = new TableColumn<FakturaRow, Number>("VAT %");
        cVat.setCellValueFactory(c -> c.getValue().vatProperty());

        var cBrutto = new TableColumn<FakturaRow, Number>("Brutto");
        cBrutto.setCellValueFactory(c -> c.getValue().bruttoProperty());

        table.getColumns().addAll(cId, cNumer, cData, cKontr, cNetto, cVat, cBrutto);

        // ===== formularz =====
        var tfNumer = new TextField();
        tfNumer.setPromptText("FV/1/2026");

        var dpData = new DatePicker(LocalDate.now());

        var tfKontr = new TextField();
        tfKontr.setPromptText("Nazwa kontrahenta");

        var tfNetto = new TextField("0.00");
        var tfVat = new TextField("23.00");
        var tfBrutto = new TextField("0.00");

        var msg = new Label();

        Runnable recalc = () -> {
            try {
                double netto = parseDouble(tfNetto.getText());
                double vat = parseDouble(tfVat.getText());
                double brutto = netto * (1.0 + vat / 100.0);
                tfBrutto.setText(String.format(java.util.Locale.US, "%.2f", brutto));
                msg.setText("");
            } catch (Exception ex) {
                msg.setText("Błędne liczby (netto/vat).");
            }
        };

        tfNetto.textProperty().addListener((a,b,c) -> recalc.run());
        tfVat.textProperty().addListener((a,b,c) -> recalc.run());
        recalc.run();

        var btnAdd = new Button("Dodaj");
        var btnUpdate = new Button("Zapisz edycję");
        var btnDelete = new Button("Usuń");
        var btnClear = new Button("Wyczyść");
        var btnRefresh = new Button("Odśwież");

        // blokada edycji dla nie-menadżera
        btnAdd.setDisable(!managerPlus);
        btnUpdate.setDisable(!managerPlus);
        btnDelete.setDisable(!managerPlus);

        var grid = new GridPane();
        grid.setHgap(10); grid.setVgap(10);
        grid.addRow(0, new Label("Numer:"), tfNumer);
        grid.addRow(1, new Label("Data:"), dpData);
        grid.addRow(2, new Label("Kontrahent:"), tfKontr);
        grid.addRow(3, new Label("Netto:"), tfNetto);
        grid.addRow(4, new Label("VAT (%):"), tfVat);
        grid.addRow(5, new Label("Brutto:"), tfBrutto);

        var buttons = new HBox(10, btnAdd, btnUpdate, btnDelete);
        var buttons2 = new HBox(10, btnClear, btnRefresh);
        var right = new VBox(12,
                new Label("Faktura (formularz)"),
                grid,
                buttons,
                buttons2,
                msg
        );
        right.setPrefWidth(420);

        root.setCenter(table);
        root.setRight(right);

        // ===== helpers =====
        Runnable clearForm = () -> {
            tfNumer.setText("");
            dpData.setValue(LocalDate.now());
            tfKontr.setText("");
            tfNetto.setText("0.00");
            tfVat.setText("23.00");
            recalc.run();
            table.getSelectionModel().clearSelection();
            msg.setText("");
        };

        Runnable load = () -> runCmd("INVOICE_LIST|" + session.getToken(), resp -> {
            // OK|COUNT|n|id;numer;data;kontrahent;netto;vat;brutto|...
            table.getItems().clear();

            String[] p = resp.split("\\|", -1);
            if (p.length < 3) return;

            for (int i = 3; i < p.length; i++) {
                String[] c = p[i].split(";", -1);
                if (c.length < 7) continue;

                int id = safeInt(c[0]);
                String numer = c[1];
                String data = c[2];
                String kontr = c[3];
                double netto = safeDouble(c[4]);
                double vat = safeDouble(c[5]);
                double brutto = safeDouble(c[6]);

                table.getItems().add(new FakturaRow(id, numer, data, kontr, netto, vat, brutto));
            }
        });

        // klik w tabelę -> wypełnij formularz
        table.getSelectionModel().selectedItemProperty().addListener((obs, oldV, sel) -> {
            if (sel == null) return;
            tfNumer.setText(sel.getNumer());
            dpData.setValue(LocalDate.parse(sel.getData()));
            tfKontr.setText(sel.getKontrahent());
            tfNetto.setText(String.format(java.util.Locale.US, "%.2f", sel.getNetto()));
            tfVat.setText(String.format(java.util.Locale.US, "%.2f", sel.getVat()));
            tfBrutto.setText(String.format(java.util.Locale.US, "%.2f", sel.getBrutto()));
            msg.setText("");
        });

        btnRefresh.setOnAction(e -> load.run());
        btnClear.setOnAction(e -> clearForm.run());

        btnAdd.setOnAction(e -> {
            if (!managerPlus) return;

            String numer = tfNumer.getText().trim();
            String kontr = tfKontr.getText().trim();
            if (numer.isEmpty() || kontr.isEmpty()) { msg.setText("Uzupełnij numer i kontrahenta."); return; }

            String data = dpData.getValue() != null ? dpData.getValue().toString() : LocalDate.now().toString();
            String netto = normalizeNumber(tfNetto.getText());
            String vat = normalizeNumber(tfVat.getText());
            recalc.run();
            String brutto = normalizeNumber(tfBrutto.getText());

            // uwaga: usuń znaki rozdzielające protokół
            numer = sanitizePipe(numer);
            kontr = sanitizePipe(kontr);

            String cmd = "INVOICE_ADD|" + session.getToken()
                    + "|" + numer
                    + "|" + data
                    + "|" + kontr
                    + "|" + netto
                    + "|" + vat
                    + "|" + brutto;

            runCmd(cmd, r -> {
                msg.setText(r);
                load.run();
                clearForm.run();
            });
        });

        btnUpdate.setOnAction(e -> {
            if (!managerPlus) return;

            FakturaRow sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) { msg.setText("Wybierz fakturę z tabeli."); return; }

            String numer = sanitizePipe(tfNumer.getText().trim());
            String kontr = sanitizePipe(tfKontr.getText().trim());
            if (numer.isEmpty() || kontr.isEmpty()) { msg.setText("Uzupełnij numer i kontrahenta."); return; }

            String data = dpData.getValue() != null ? dpData.getValue().toString() : LocalDate.now().toString();
            String netto = normalizeNumber(tfNetto.getText());
            String vat = normalizeNumber(tfVat.getText());
            recalc.run();
            String brutto = normalizeNumber(tfBrutto.getText());

            String cmd = "INVOICE_UPDATE|" + session.getToken()
                    + "|" + sel.getId()
                    + "|" + numer
                    + "|" + data
                    + "|" + kontr
                    + "|" + netto
                    + "|" + vat
                    + "|" + brutto;

            runCmd(cmd, r -> {
                msg.setText(r);
                load.run();
            });
        });

        btnDelete.setOnAction(e -> {
            if (!managerPlus) return;

            FakturaRow sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) { msg.setText("Wybierz fakturę z tabeli."); return; }

            Alert a = new Alert(Alert.AlertType.CONFIRMATION, "Usunąć fakturę ID=" + sel.getId() + " ?", ButtonType.YES, ButtonType.NO);
            a.showAndWait();
            if (a.getResult() != ButtonType.YES) return;

            runCmd("INVOICE_DELETE|" + session.getToken() + "|" + sel.getId(), r -> {
                msg.setText(r);
                load.run();
                clearForm.run();
            });
        });

        // start
        load.run();
        return root;
    }
    private Node createKosztyAnalizaView() {
        var root = new BorderPane();
        root.setPadding(new Insets(12));

        // filtr roku: 0 = wszystkie lata
        int currentYear = LocalDate.now().getYear();
        var yearBox = new ComboBox<Integer>();
        yearBox.getItems().add(0);
        for (int y = currentYear - 5; y <= currentYear + 1; y++) yearBox.getItems().add(y);
        yearBox.setValue(0);

        var btnRefresh = new Button("Odśwież");
        var status = new Label();

        var top = new HBox(10, new Label("Rok (0=wszystkie):"), yearBox, btnRefresh, status);
        top.setAlignment(Pos.CENTER_LEFT);

        // tabela wyników
        var table = new TableView<KosztMonthRow>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        var cYm = new TableColumn<KosztMonthRow, String>("Miesiąc");
        cYm.setCellValueFactory(c -> c.getValue().ymProperty());

        var cNetto = new TableColumn<KosztMonthRow, Number>("Suma netto");
        cNetto.setCellValueFactory(c -> c.getValue().nettoProperty());

        var cBrutto = new TableColumn<KosztMonthRow, Number>("Suma brutto");
        cBrutto.setCellValueFactory(c -> c.getValue().bruttoProperty());

        table.getColumns().addAll(cYm, cNetto, cBrutto);

        Runnable load = () -> {
            int year = yearBox.getValue() == null ? 0 : yearBox.getValue();

            // OK|COUNT|n|yyyy-mm;netto;brutto|...
            String cmd = "INVOICE_SUM_BY_MONTH|" + session.getToken() + "|" + year;

            runCmd(cmd, resp -> {
                table.getItems().clear();
                String[] p = resp.split("\\|", -1);
                for (int i = 3; i < p.length; i++) {
                    String[] c = p[i].split(";", -1);
                    if (c.length < 3) continue;
                    String ym = c[0];
                    double netto = safeDouble(c[1]);
                    double brutto = safeDouble(c[2]);
                    table.getItems().add(new KosztMonthRow(ym, netto, brutto));
                }
                status.setText("OK");
            });
        };

        btnRefresh.setOnAction(e -> load.run());
        yearBox.setOnAction(e -> load.run());

        root.setTop(top);
        root.setCenter(table);

        load.run();
        return root;
    }
    public static class FakturaRow {
        private final javafx.beans.property.IntegerProperty id = new javafx.beans.property.SimpleIntegerProperty();
        private final javafx.beans.property.StringProperty numer = new javafx.beans.property.SimpleStringProperty();
        private final javafx.beans.property.StringProperty data = new javafx.beans.property.SimpleStringProperty();
        private final javafx.beans.property.StringProperty kontrahent = new javafx.beans.property.SimpleStringProperty();
        private final javafx.beans.property.DoubleProperty netto = new javafx.beans.property.SimpleDoubleProperty();
        private final javafx.beans.property.DoubleProperty vat = new javafx.beans.property.SimpleDoubleProperty();
        private final javafx.beans.property.DoubleProperty brutto = new javafx.beans.property.SimpleDoubleProperty();

        public FakturaRow(int id, String numer, String data, String kontrahent, double netto, double vat, double brutto) {
            this.id.set(id);
            this.numer.set(numer);
            this.data.set(data);
            this.kontrahent.set(kontrahent);
            this.netto.set(netto);
            this.vat.set(vat);
            this.brutto.set(brutto);
        }

        public int getId() { return id.get(); }
        public String getNumer() { return numer.get(); }
        public String getData() { return data.get(); }
        public String getKontrahent() { return kontrahent.get(); }
        public double getNetto() { return netto.get(); }
        public double getVat() { return vat.get(); }
        public double getBrutto() { return brutto.get(); }

        public javafx.beans.property.IntegerProperty idProperty() { return id; }
        public javafx.beans.property.StringProperty numerProperty() { return numer; }
        public javafx.beans.property.StringProperty dataProperty() { return data; }
        public javafx.beans.property.StringProperty kontrahentProperty() { return kontrahent; }
        public javafx.beans.property.DoubleProperty nettoProperty() { return netto; }
        public javafx.beans.property.DoubleProperty vatProperty() { return vat; }
        public javafx.beans.property.DoubleProperty bruttoProperty() { return brutto; }
    }

    public static class KosztMonthRow {
        private final javafx.beans.property.StringProperty ym = new javafx.beans.property.SimpleStringProperty();
        private final javafx.beans.property.DoubleProperty netto = new javafx.beans.property.SimpleDoubleProperty();
        private final javafx.beans.property.DoubleProperty brutto = new javafx.beans.property.SimpleDoubleProperty();

        public KosztMonthRow(String ym, double netto, double brutto) {
            this.ym.set(ym);
            this.netto.set(netto);
            this.brutto.set(brutto);
        }

        public javafx.beans.property.StringProperty ymProperty() { return ym; }
        public javafx.beans.property.DoubleProperty nettoProperty() { return netto; }
        public javafx.beans.property.DoubleProperty bruttoProperty() { return brutto; }
    }

    // ===== helpers (liczby + bezpieczeństwo protokołu) =====
    private static String sanitizePipe(String s) {
        if (s == null) return "";
        return s.replace("|", " ").trim();
    }
    private static String normalizeNumber(String s) {
        if (s == null) return "0";
        return s.trim().replace(",", ".");
    }
    private static double parseDouble(String s) {
        return Double.parseDouble(normalizeNumber(s));
    }
    private static int safeInt(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; }
    }
    private static double safeDouble(String s) {
        try { return parseDouble(s); } catch (Exception e) { return 0.0; }
    }


}
