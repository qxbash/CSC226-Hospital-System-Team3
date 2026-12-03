package gui;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.NoSuchElementException;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import staff_assignment.Seniority;
import staff_assignment.StaffMember;



/** "Dashboard" tab: hospital-wide counts and staff assignment. */
public class DashboardPanel extends VBox {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final AppModel model;
    private final Label patientsStat = new Label();
    private final Label waitingStat = new Label();
    private final Label staffStat = new Label();
    private final Label mapStat = new Label();
    private final TableView<StaffMember> staffTable;
    private final ObservableList<String> staffLog = FXCollections.observableArrayList();

  

    public DashboardPanel(AppModel model) {
        super(8);
        this.model = model;

        HBox stats = new HBox(12, card(patientsStat), card(waitingStat), card(staffStat), card(mapStat));

        staffTable = new TableView<>(model.staffData());
        staffTable.getColumns().add(Ui.strCol("Staff ID", StaffMember::getStaffId));
        staffTable.getColumns().add(Ui.strCol("Name", StaffMember::getName));
        staffTable.getColumns().add(Ui.strCol("Seniority", s -> s.getSeniority().toString()));
        staffTable.getColumns().add(Ui.intCol("Case load", StaffMember::getCaseLoad));
        staffTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        // add staff
        TextField sid = Ui.field("Staff ID"), sname = Ui.field("Name");
        ComboBox<Seniority> slevel = new ComboBox<>(FXCollections.observableArrayList(Seniority.values()));
        slevel.getSelectionModel().select(Seniority.NURSE);
        Button addStaff = new Button("Add staff");
        addStaff.setOnAction(e -> {
            if (sid.getText().isBlank() || sname.getText().isBlank() || slevel.getValue() == null) {
                Ui.error("Enter a staff ID, name and seniority.");
                return;
            }
            try {
                StaffMember m = new StaffMember(sid.getText().trim(), sname.getText().trim(), slevel.getValue());
                model.roster().addStaff(m);
                model.staffData().add(m);
                sid.clear(); sname.clear();
                model.sortStaff();
            } catch (IllegalArgumentException ex) {
                Ui.error(ex.getMessage());
            }
        });

        // assign case
        TextField pid = Ui.field("Patient ID"), treatment = Ui.field("Treatment");
        ComboBox<Seniority> required = new ComboBox<>(FXCollections.observableArrayList(Seniority.values()));
        required.getSelectionModel().select(Seniority.NURSE);
        Button assign = new Button("Assign case");
        assign.setOnAction(e -> {
            if (pid.getText().isBlank() || treatment.getText().isBlank()) { Ui.error("Enter a patient ID and treatment."); return; }
            try {
                StaffMember m = model.roster().assignTreatment(pid.getText().trim(), treatment.getText().trim(),
                        LocalDateTime.now().format(TS), required.getValue());
                staffLog.add(0, pid.getText().trim() + " " + treatment.getText().trim() + " -> " + m.getName());
                model.sortStaff();
            } catch (NoSuchElementException ex) {
                Ui.error(ex.getMessage());
            }
        });
        Button release = new Button("Release selected (finish case)");
        release.setOnAction(e -> {
            StaffMember m = staffTable.getSelectionModel().getSelectedItem();
            if (m == null) { Ui.info("Select a staff member first."); return; }
            model.roster().release(m);
            staffLog.add(0, "released one case from " + m.getName());
            model.sortStaff();
        });
        Button undo = new Button("Undo last assignment");
        undo.setOnAction(e -> {
            StaffMember m = model.roster().undoLastAssignment();
            if (m == null) { Ui.info("Nothing to undo."); return; }
            staffLog.add(0, "undid last assignment (" + m.getName() + ")");
            model.sortStaff();
        });

        ListView<String> log = new ListView<>(staffLog);
        log.setPrefHeight(120);
        getChildren().addAll(
                new Label("Overview"), stats,
                new Label("Staff roster"), staffTable,
                new FlowPane(6, 6, sid, sname, slevel, addStaff),
                new FlowPane(6, 6, pid, treatment, new Label("Requires at least"), required, assign),
                new HBox(6, release, undo),
                new Label("Activity"), log);
        VBox.setVgrow(staffTable, Priority.ALWAYS);
        setPadding(new Insets(12));

        model.addListener(this::refresh);
        refresh();
    }

    private static VBox card(Label value) {
        value.setStyle("-fx-font-size: 15px; -fx-font-weight: bold;");
        VBox box = new VBox(value);
        box.setPadding(new Insets(10, 16, 10, 16));
        box.setStyle("-fx-border-color: lightgray; -fx-border-radius: 4; -fx-background-radius: 4;");
        return box;
    }

    private void refresh() {
        patientsStat.setText("Patients: " + model.registry().getPatientRegistry().length);
        waitingStat.setText("Waiting: " + model.waitingRoom().size());
        staffStat.setText("Staff: " + model.roster().size());
        mapStat.setText("Map: " + model.graph().locationCount() + " locations");
        staffTable.refresh();
    }
}