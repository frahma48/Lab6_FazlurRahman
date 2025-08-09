
package lab6.demo1;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.security.SecureRandom;
import java.sql.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

public class Main extends Application {

    // --- UPDATE THESE to match your MySQL setup ---
    private static final String DB_URL = "jdbc:mysql://localhost:3306/lab6?useSSL=false&serverTimezone=UTC";
    private static final String DB_USER = "root"; // your MySQL username
    private static final String DB_PASS = "Happy@2022"; // your MySQL password
    // -----------------------------------------------




    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private ComboBox<Integer> cbMin;
    private ComboBox<Integer> cbMax;
    private Spinner<Integer> spQuantity;
    private Spinner<Integer> spRuns;
    private TextArea taOutput;
    private Label lblStatus;

    @Override
    public void start(Stage stage) {
        stage.setTitle("Quick Pick Lotto");

        List<Integer> nums = IntStream.rangeClosed(0, 100).boxed().toList();

        cbMin = new ComboBox<>(FXCollections.observableArrayList(nums));
        cbMax = new ComboBox<>(FXCollections.observableArrayList(nums));
        cbMin.setValue(1);
        cbMax.setValue(42);

        spQuantity = new Spinner<>(1, 100, 6);
        spRuns = new Spinner<>(1, 5, 1);

        Button btnGenerate = new Button("Generate Lotto Numbers");
        btnGenerate.setOnAction(e -> onGenerate());

        taOutput = new TextArea();
        taOutput.setEditable(false);
        taOutput.setPrefRowCount(8);

        lblStatus = new Label("Ready.");

        GridPane controls = new GridPane();
        controls.setHgap(10);
        controls.setVgap(10);
        controls.add(new Label("Minimum number:"), 0, 0);
        controls.add(cbMin, 1, 0);
        controls.add(new Label("Maximum number:"), 0, 1);
        controls.add(cbMax, 1, 1);
        controls.add(new Label("Quantity of balls:"), 0, 2);
        controls.add(spQuantity, 1, 2);
        controls.add(new Label("Runs (1-5):"), 0, 3);
        controls.add(spRuns, 1, 3);
        controls.add(btnGenerate, 0, 4, 2, 1);

        VBox root = new VBox(10, controls, new Label("Your lotto numbers are:"), taOutput, lblStatus);
        root.setPadding(new Insets(12));

        Scene scene = new Scene(root, 450, 380);
        stage.setScene(scene);
        stage.show();
    }

    private void onGenerate() {
        int min = cbMin.getValue();
        int max = cbMax.getValue();
        int quantity = spQuantity.getValue();
        int runs = spRuns.getValue();

        if (min > max) {
            showAlert("Validation error", "Minimum must be <= Maximum.");
            return;
        }
        if (quantity > (max - min + 1)) {
            showAlert("Validation error", "Quantity cannot be greater than range size.");
            return;
        }

        taOutput.clear();
        lblStatus.setText("Starting " + runs + " run(s)...");

        ExecutorService executor = Executors.newFixedThreadPool(Math.min(runs, 5));

        for (int runNo = 1; runNo <= runs; runNo++) {
            final int rn = runNo;
            executor.submit(new LottoTask(rn, min, max, quantity));
        }

        executor.shutdown();
    }

    private void showAlert(String title, String message) {
        Alert a = new Alert(Alert.AlertType.ERROR);
        a.setTitle(title);
        a.setHeaderText(null);
        a.setContentText(message);
        a.showAndWait();
    }

    private class LottoTask implements Runnable {
        private final int runNumber;
        private final int min;
        private final int max;
        private final int qty;

        LottoTask(int runNumber, int min, int max, int qty) {
            this.runNumber = runNumber;
            this.min = min;
            this.max = max;
            this.qty = qty;
        }

        @Override
        public void run() {
            try {
                Set<Integer> set = new HashSet<>();
                while (set.size() < qty) {
                    int n = SECURE_RANDOM.nextInt(max - min + 1) + min;
                    set.add(n);
                }
                List<Integer> list = new ArrayList<>(set);
                Collections.sort(list);
                String numbersStr = String.join(",", list.stream().map(String::valueOf).toList());

                insertResultIntoDB(runNumber, min, max, qty, numbersStr);

                Platform.runLater(() -> {
                    taOutput.appendText("Run " + runNumber + ": " + numbersStr + "\n");
                    lblStatus.setText("Last run " + runNumber + " saved to DB.");
                });

            } catch (Exception ex) {
                Platform.runLater(() -> {
                    taOutput.appendText("Run " + runNumber + " failed: " + ex.getMessage() + "\n");
                    lblStatus.setText("Error on run " + runNumber);
                });
            }
        }
    }

    private void insertResultIntoDB(int runNumber, int min, int max, int qty, String numbers) throws SQLException {
        try { Class.forName("com.mysql.cj.jdbc.Driver"); } catch (ClassNotFoundException ignored) {}
        String sql = "INSERT INTO lotto_results (run_number, min_val, max_val, quantity, numbers) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, runNumber);
            ps.setInt(2, min);
            ps.setInt(3, max);
            ps.setInt(4, qty);
            ps.setString(5, numbers);
            ps.executeUpdate();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}

