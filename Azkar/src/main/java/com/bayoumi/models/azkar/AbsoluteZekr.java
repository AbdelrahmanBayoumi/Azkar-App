package com.bayoumi.models.azkar;

import com.bayoumi.models.settings.LanguageBundle;
import com.bayoumi.storage.DatabaseManager;
import com.bayoumi.storage.repository.AbsoluteZekrRepository;
import com.bayoumi.storage.repository.AbsoluteZekrRepository.ZekrRow;
import com.bayoumi.util.Logger;
import com.bayoumi.util.Utility;
import com.bayoumi.util.gui.BuilderUI;
import com.bayoumi.util.gui.HelperMethods;
import com.jfoenix.controls.datamodels.treetable.RecursiveTreeObject;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.TextArea;
import javafx.stage.Stage;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.ResourceBundle;

public class AbsoluteZekr extends RecursiveTreeObject<AbsoluteZekr> {
    public final static ObservableList<AbsoluteZekr> absoluteZekrObservableList = FXCollections.observableArrayList();
    private static final BooleanProperty deleteAllInProgress = new SimpleBooleanProperty(false);
    private int id;
    private String text;

    public AbsoluteZekr(int id, String text) {
        this.id = id;
        this.text = text;
    }

    public static BooleanProperty deleteAllInProgressProperty() {
        return deleteAllInProgress;
    }

    public static void deleteAllFromDatabase(Connection connection) throws SQLException {
        new AbsoluteZekrRepository(() -> connection).deleteAll();
    }

    @FunctionalInterface
    private interface SqlRepositoryAction {
        void execute(AbsoluteZekrRepository repository) throws SQLException;
    }

    public static void deleteAll() {
        final ResourceBundle bundle = LanguageBundle.getInstance().getResourceBundle();
        runConfirmedDbMutation(
                Utility.toUTF(bundle.getString("deleteAllAzkarWarning")),
                AbsoluteZekrRepository::deleteAll,
                AbsoluteZekr.class.getName() + ".deleteAll()",
                Utility.toUTF(bundle.getString("deleteAllAzkarError"))
        );
    }

    public static void returnDefault() {
        final ResourceBundle bundle = LanguageBundle.getInstance().getResourceBundle();
        runConfirmedDbMutation(
                Utility.toUTF(bundle.getString("retrieveDefaultAzkarWarning")),
                AbsoluteZekrRepository::restoreDefaults,
                AbsoluteZekr.class.getName() + ".returnDefault()",
                null
        );
    }

    private static void runConfirmedDbMutation(String confirmMessage, SqlRepositoryAction action,
                                               String logContext, String errorMessage) {
        if (deleteAllInProgress.get() || !BuilderUI.showConfirmAlert(true, confirmMessage)) {
            return;
        }
        deleteAllInProgress.set(true);
        new Thread(() -> {
            try {
                AbsoluteZekrRepository repository = new AbsoluteZekrRepository(() -> DatabaseManager.getInstance().con);
                action.execute(repository);
                List<ZekrRow> rows = repository.findAll();
                Platform.runLater(() -> applyLoadedRows(rows));
            } catch (Exception ex) {
                Logger.error(null, ex, logContext);
                if (errorMessage != null) {
                    Platform.runLater(() -> BuilderUI.showOkAlert(
                            Alert.AlertType.ERROR,
                            errorMessage,
                            LanguageBundle.getInstance().getResourceBundle()
                    ));
                }
            } finally {
                Platform.runLater(() -> deleteAllInProgress.set(false));
            }
        }).start();
    }

    public static boolean fetchData() {
        try {
            List<ZekrRow> rows = new AbsoluteZekrRepository(() -> DatabaseManager.getInstance().con).findAll();
            applyLoadedRows(rows);
            return true;
        } catch (Exception ex) {
            Logger.error(null, ex, AbsoluteZekr.class.getName() + ".fetchData()");
        }
        return false;
    }

    private static long refreshGeneration = 0;

    public static void applyLoadedRows(List<ZekrRow> rows) {
        refreshGeneration++;
        List<AbsoluteZekr> loaded = new ArrayList<>(rows.size());
        for (ZekrRow row : rows) {
            loaded.add(new AbsoluteZekr(row.getId(), row.getText()));
        }
        absoluteZekrObservableList.setAll(loaded);
    }

    public static void applyLoadedRowsBatched(List<ZekrRow> rows, int batchSize, Runnable onComplete) {
        final long generation = ++refreshGeneration;
        final int safeBatchSize = Math.max(1, batchSize);
        absoluteZekrObservableList.clear();
        if (rows.isEmpty()) {
            if (onComplete != null) {
                onComplete.run();
            }
            return;
        }
        scheduleNextBatch(rows, 0, safeBatchSize, generation, onComplete);
    }

    private static void scheduleNextBatch(List<ZekrRow> rows, int offset, int batchSize,
                                          long generation, Runnable onComplete) {
        if (generation != refreshGeneration) {
            return;
        }
        int end = Math.min(offset + batchSize, rows.size());
        List<AbsoluteZekr> chunk = new ArrayList<>(end - offset);
        for (int i = offset; i < end; i++) {
            ZekrRow row = rows.get(i);
            chunk.add(new AbsoluteZekr(row.getId(), row.getText()));
        }
        absoluteZekrObservableList.addAll(chunk);
        if (end < rows.size()) {
            Platform.runLater(() -> scheduleNextBatch(rows, end, batchSize, generation, onComplete));
        } else if (onComplete != null) {
            onComplete.run();
        }
    }

    public void editWithDialog() {
        try {
            final ResourceBundle bundle = LanguageBundle.getInstance().getResourceBundle();
            String title = Utility.toUTF(bundle.getString("zekr"));
            String newValue = (this.text != null && (this.text.contains("\n") || this.text.contains("\r")))
                    ? showMultilineEditDialog(title, this.text, bundle)
                    : BuilderUI.showEditTextField(title, this.text);
            if (!newValue.isEmpty()) {
                new AbsoluteZekrRepository(() -> DatabaseManager.getInstance().con).updateText(this.id, newValue);
                AbsoluteZekr.fetchData();
            }
        } catch (SQLException ex) {
            Logger.error(null, ex, getClass().getName() + ".update(id: " + this.id + ")");
        }
    }

    private static String showMultilineEditDialog(String title, String initialText, ResourceBundle bundle) {
        Dialog<String> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.getDialogPane().getStylesheets().setAll(com.bayoumi.models.settings.Settings.getInstance().getThemeFilesCSS());
        dialog.getDialogPane().setNodeOrientation(NodeOrientation.valueOf(Utility.toUTF(bundle.getString("dir"))));
        if (dialog.getDialogPane().getScene() != null && dialog.getDialogPane().getScene().getWindow() instanceof Stage) {
            HelperMethods.SetIcon((Stage) dialog.getDialogPane().getScene().getWindow());
        }
        TextArea editor = new TextArea(initialText);
        editor.setWrapText(true);
        editor.setPrefRowCount(6);
        dialog.getDialogPane().setContent(editor);
        ButtonType saveBtn = new ButtonType(Utility.toUTF(bundle.getString("Ok")), ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelBtn = new ButtonType(Utility.toUTF(bundle.getString("close")), ButtonBar.ButtonData.CANCEL_CLOSE);
        dialog.getDialogPane().getButtonTypes().setAll(saveBtn, cancelBtn);
        dialog.setResultConverter(btn -> btn == saveBtn ? editor.getText().trim() : "");
        Optional<String> result = dialog.showAndWait();
        return result.orElse("");
    }

    public void deleteWithConfirmation() {
        try {
            final ResourceBundle bundle = LanguageBundle.getInstance().getResourceBundle();
            if (BuilderUI.showConfirmAlert(true, Utility.toUTF(bundle.getString("delete")) + " " +
                    Utility.toUTF(bundle.getString("zekr")) + " " + Utility.toUTF(bundle.getString("questionMark")))) {
                new AbsoluteZekrRepository(() -> DatabaseManager.getInstance().con).deleteById(this.id);
                AbsoluteZekr.fetchData();
            }
        } catch (SQLException ex) {
            Logger.error(null, ex, getClass().getName() + ".delete(id: " + this.id + ")");
        }
    }

    public void insert() {
        try {
            new AbsoluteZekrRepository(() -> DatabaseManager.getInstance().con).insert(this.text);
        } catch (SQLException ex) {
            Logger.error(null, ex, getClass().getName() + ".insert(text: " + this.text + ")");
        }
    }

    @Override
    public String toString() {
        return "AbsoluteZekr{" +
                "id=" + id +
                ", text='" + text + '\'' +
                '}';
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }
}
