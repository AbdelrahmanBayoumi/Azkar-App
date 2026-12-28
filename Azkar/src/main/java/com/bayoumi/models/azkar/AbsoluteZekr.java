package com.bayoumi.models.azkar;

import com.bayoumi.models.settings.LanguageBundle;
import com.bayoumi.storage.DatabaseManager;
import com.bayoumi.util.Logger;
import com.bayoumi.util.Utility;
import com.bayoumi.util.gui.BuilderUI;
import com.bayoumi.util.gui.button.TableViewButton;
import com.jfoenix.controls.datamodels.treetable.RecursiveTreeObject;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIcon;
import de.jensd.fx.glyphs.fontawesome.FontAwesomeIconView;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.Event;
import javafx.scene.control.Alert;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

public class AbsoluteZekr extends RecursiveTreeObject<AbsoluteZekr> {
    public final static ObservableList<AbsoluteZekr> absoluteZekrObservableList = FXCollections.observableArrayList();
    private static final BooleanProperty deleteAllInProgress = new SimpleBooleanProperty(false);
    private int id;
    private String text;
    private TableViewButton edit;
    private TableViewButton delete;

    public AbsoluteZekr(int id, String text) {
        this.id = id;
        this.text = text;
        edit = new TableViewButton("", new FontAwesomeIconView(FontAwesomeIcon.EDIT));
        delete = new TableViewButton("", new FontAwesomeIconView(FontAwesomeIcon.TRASH));
        edit.setOnAction(this::update);
        delete.setOnAction(this::delete);
    }

    public static BooleanProperty deleteAllInProgressProperty() {
        return deleteAllInProgress;
    }

    public static void deleteAllFromDatabase(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM absolute_zekr;")) {
            statement.executeUpdate();
        }
    }

    @FunctionalInterface
    private interface SqlConnectionAction {
        void execute(Connection connection) throws SQLException;
    }

    public static void deleteAll() {
        final ResourceBundle bundle = LanguageBundle.getInstance().getResourceBundle();
        runConfirmedDbMutation(
                Utility.toUTF(bundle.getString("deleteAllAzkarWarning")),
                AbsoluteZekr::deleteAllFromDatabase,
                AbsoluteZekr.class.getName() + ".deleteAll()",
                Utility.toUTF(bundle.getString("deleteAllAzkarError"))
        );
    }

    public static void returnDefault() {
        final ResourceBundle bundle = LanguageBundle.getInstance().getResourceBundle();
        runConfirmedDbMutation(
                Utility.toUTF(bundle.getString("retrieveDefaultAzkarWarning")),
                connection -> {
                    deleteAllFromDatabase(connection);
                    try (PreparedStatement insertStatement = connection.prepareStatement("INSERT INTO absolute_zekr SELECT * FROM absolute_zekr_default;")) {
                        insertStatement.execute();
                    }
                },
                AbsoluteZekr.class.getName() + ".returnDefault()",
                null
        );
    }

    private static void runConfirmedDbMutation(String confirmMessage, SqlConnectionAction action,
                                               String logContext, String errorMessage) {
        if (deleteAllInProgress.get() || !BuilderUI.showConfirmAlert(true, confirmMessage)) {
            return;
        }
        deleteAllInProgress.set(true);
        new Thread(() -> {
            try {
                Connection connection = DatabaseManager.getInstance().con;
                synchronized (connection) {
                    action.execute(connection);
                }
                Platform.runLater(AbsoluteZekr::fetchData);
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
            List<AbsoluteZekr> loaded = new ArrayList<>();
            Connection connection = DatabaseManager.getInstance().con;
            synchronized (connection) {
                try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM absolute_zekr");
                     ResultSet res = statement.executeQuery()) {
                    while (res.next()) {
                        loaded.add(new AbsoluteZekr(res.getInt(1), res.getString(2)));
                    }
                }
            }
            absoluteZekrObservableList.setAll(loaded);
            return true;
        } catch (Exception ex) {
            Logger.error(null, ex, AbsoluteZekr.class.getName() + ".fetchData()");
        }
        return false;
    }

    public void update(Event event) {
        try {
            final ResourceBundle bundle = LanguageBundle.getInstance().getResourceBundle();
            String newValue = BuilderUI.showEditTextField(Utility.toUTF(bundle.getString("zekr")), this.text);
            if (!newValue.isEmpty()) {
                Connection connection = DatabaseManager.getInstance().con;
                synchronized (connection) {
                    try (PreparedStatement statement = connection.prepareStatement("UPDATE absolute_zekr set text = ? WHERE id = ?")) {
                        statement.setString(1, newValue);
                        statement.setInt(2, this.id);
                        statement.executeUpdate();
                    }
                }
                AbsoluteZekr.fetchData();
            }
        } catch (SQLException ex) {
            Logger.error(null, ex, getClass().getName() + ".update(id: " + this.id + ")");
        }
    }

    private void delete(Event event) {
        try {
            final ResourceBundle bundle = LanguageBundle.getInstance().getResourceBundle();
            if (BuilderUI.showConfirmAlert(true, Utility.toUTF(bundle.getString("delete")) + " " +
                    Utility.toUTF(bundle.getString("zekr")) + " " + Utility.toUTF(bundle.getString("questionMark")))) {
                Connection connection = DatabaseManager.getInstance().con;
                synchronized (connection) {
                    try (PreparedStatement statement = connection.prepareStatement("DELETE FROM absolute_zekr WHERE id = ?")) {
                        statement.setInt(1, this.id);
                        statement.executeUpdate();
                    }
                }
                AbsoluteZekr.fetchData();
            }
        } catch (SQLException ex) {
            Logger.error(null, ex, getClass().getName() + ".delete(id: " + this.id + ")");
        }
    }

    public void insert() {
        try {
            Connection connection = DatabaseManager.getInstance().con;
            synchronized (connection) {
                try (PreparedStatement statement = connection.prepareStatement("INSERT INTO absolute_zekr (TEXT) VALUES(?)")) {
                    statement.setString(1, this.text);
                    statement.execute();
                }
            }
        } catch (SQLException ex) {
            Logger.error(null, ex, getClass().getName() + ".insert(text: " + this.text + ")");
        }
    }


    public TableViewButton getEdit() {
        return edit;
    }

    public void setEdit(TableViewButton edit) {
        this.edit = edit;
    }

    public TableViewButton getDelete() {
        return delete;
    }

    public void setDelete(TableViewButton delete) {
        this.delete = delete;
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
