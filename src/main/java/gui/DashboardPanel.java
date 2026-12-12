package gui;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import staff_assignment.Seniority;
import staff_assignment.StaffMember;



/**
 * "Dashboard" tab: hospital-wide counts, waiting patients per triage level,
 * free/busy staff and the staff roster. Every count is read from the model classes
 * (EmergencyWaitingRoom, StaffRoster), never counted here.
 * Staff are only assigned and released through visits (Visit tab -> VisitService),
 * so this tab never calls roster.assign/assignTreatment/release directly.
 */
public class DashboardPanel extends VBox {

    private final AppModel model;
    private final Label patientsStat = new Label();
    private final Label waitingStat = new Label();
    private final Label staffStat = new Label();
    private final Label mapStat = new Label();
    private final Label[] levelStats = { new Label(), new Label(), new Label(), new Label() }; // levels 1-4
    private final Label freeStat = new Label();
    private final Label busyStat = new Label();
    private final TableView<StaffMember> staffTable;

    public DashboardPanel(AppModel model) {
        super(8);
        this.model = model;

        HBox stats = new HBox(12, card(patientsStat, "accent-red"), card(waitingStat, "accent-orange"),
                card(staffStat, "accent-yellow"), card(mapStat, "accent-green"));
        HBox levels = new HBox(12, card(levelStats[0], "accent-red"), card(levelStats[1], "accent-orange"),
                card(levelStats[2], "accent-yellow"), card(levelStats[3], "accent-green"));
        HBox staffLoad = new HBox(12, card(freeStat, "accent-red"), card(busyStat, "accent-orange"));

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
        Button addStaff = Ui.button("Add staff", "btn-primary");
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

        getChildren().addAll(
                Ui.title("Overview"), stats,
                Ui.title("Waiting by triage level"), levels,
                Ui.title("Staff availability"), staffLoad,
                Ui.title("Staff roster"), staffTable,
                new FlowPane(6, 6, sid, sname, slevel, addStaff),
                Ui.hint("Staff are assigned and released from the Visit tab."));
        VBox.setVgrow(staffTable, Priority.ALWAYS);
        setPadding(new Insets(12));

        model.addListener(this::refresh);
        refresh();
    }

    /** One stat tile; accent is a colour class from Style.css (accent-aqua, accent-orange, ...). */
    private static VBox card(Label value, String accent) {
        value.getStyleClass().add("stat-value");
        VBox box = new VBox(value);
        box.getStyleClass().addAll("stat-card", accent);
        return box;
    }

    private void refresh() {
        patientsStat.setText("Patients: " + model.registry().getPatientRegistry().length);
        waitingStat.setText("Waiting: " + model.waitingRoom().size());
        staffStat.setText("Staff: " + model.roster().size());
        mapStat.setText("Map: " + model.graph().locationCount() + " locations");
        for (int level = 1; level <= 4; level++) {
            levelStats[level - 1].setText("Level " + level + ": " + model.waitingRoom().countAtLevel(level));
        }
        freeStat.setText("Free staff: " + model.roster().countFree());
        busyStat.setText("Busy staff: " + model.roster().countBusy());
        staffTable.refresh();
    }
}