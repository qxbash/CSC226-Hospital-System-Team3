package gui;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import navigation.HospitalGraph;


/** "Navigation" tab: the hospital map loaded from data/hospital-layout.csv. */
public class NavigationPanel extends VBox {

    /** One row of the hospital map table. */
    private record MapRow(String location, int connections, String neighbors) { }

    private final AppModel model;
    private final ObservableList<MapRow> mapData = FXCollections.observableArrayList();
    private final Label mapSummary = new Label();

    public NavigationPanel(AppModel model) {
        super(8);
        this.model = model;

        TableView<MapRow> mapTable = new TableView<>(mapData);
        mapTable.getColumns().add(Ui.strCol("Location", MapRow::location));
        mapTable.getColumns().add(Ui.intCol("Connections", MapRow::connections));
        mapTable.getColumns().add(Ui.strCol("Connects to (distance)", MapRow::neighbors));
        mapTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);

        mapSummary.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        Button reload = new Button("Reload hospital layout");
        reload.setOnAction(e -> {
            List<String> problems = new ArrayList<>();
            model.loadGraph(problems);
            if (problems.isEmpty()) {
                Ui.info("Hospital layout loaded: " + model.graph().locationCount() + " locations, "
                        + model.graph().connectionCount() + " connections.");
            } else {
                Ui.warn(Ui.summarize(problems));
            }
        });

        Label routeNote = new Label("Shortest-route finding is coming in a later milestone.");
        routeNote.setStyle("-fx-text-fill: gray; -fx-font-style: italic;");

        getChildren().addAll(new Label("Hospital map (loaded from " + AppModel.LAYOUT_CSV + ")"),
                mapSummary, mapTable, routeNote, reload);
        VBox.setVgrow(mapTable, Priority.ALWAYS);
        setPadding(new Insets(12));

        model.addListener(this::refresh);
        refresh();
    }

    private void refresh() {
        HospitalGraph graph = model.graph();
        List<MapRow> rows = new ArrayList<>();
        for (String location : graph.getLocations()) {
            List<HospitalGraph.Edge> edges = graph.getNeighbors(location);
            String text = edges.stream()
                    .map(edge -> edge.to() + " (" + edge.weight() + ")")
                    .collect(Collectors.joining(", "));
            rows.add(new MapRow(location, edges.size(), text));
        }
        mapData.setAll(rows);
        mapSummary.setText("Locations: " + graph.locationCount()
                + "     Connections: " + graph.connectionCount());
    }
}