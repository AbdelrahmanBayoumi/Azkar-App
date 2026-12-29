package com.bayoumi.models.azkar;

import com.bayoumi.models.settings.LanguageBundle;
import com.bayoumi.storage.DatabaseManager;
import com.bayoumi.storage.repository.AbsoluteZekrRecord;
import com.bayoumi.storage.repository.AbsoluteZekrRepository;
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

    private static AbsoluteZekrRepository repository() {
        return new AbsoluteZekrRepository(() -> DatabaseManager.getInstance().con);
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
                Utility.toUTF(bundle.getString("retrieveDefaultAzkarError"))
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
                action.execute(repository());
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
            for (AbsoluteZekrRecord record : repository().findAll()) {
                loaded.add(new AbsoluteZekr(record.getId(), record.getText()));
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
                repository().updateText(this.id, newValue);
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
                repository().deleteById(this.id);
                AbsoluteZekr.fetchData();
            }
        } catch (SQLException ex) {
            Logger.error(null, ex, getClass().getName() + ".delete(id: " + this.id + ")");
        }
    }

    public void insert() {
        try {
            repository().insert(this.text);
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
