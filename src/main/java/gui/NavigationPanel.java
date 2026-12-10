package gui;

import java.util.ArrayList;
import java.util.List;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import navigation.HospitalGraph;
import navigation.RoutingService;


/** "Navigation" tab: the hospital map loaded from data/hospital-layout.csv, plus shortest-route finding. */
public class NavigationPanel extends VBox {

    /** One row of the hospital map table. */
    private record MapRow(String location, int connections, String neighbors) { }

    private final AppModel model;
    private final ObservableList<MapRow> mapData = FXCollections.observableArrayList();
    private final Label mapSummary = new Label();
    private final ComboBox<String> fromBox = new ComboBox<>();
    private final ComboBox<String> toBox = new ComboBox<>();
    private final Label routeResult = new Label();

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

        fromBox.setPromptText("From");
        toBox.setPromptText("To");
        Button findRoute = new Button("Find Route");
        findRoute.setOnAction(e -> findRoute());
        routeResult.setWrapText(true);

        Label routeTitle = new Label("Find shortest route");
        routeTitle.setStyle("-fx-font-weight: bold;");

        getChildren().addAll(new Label("Hospital map (loaded from " + AppModel.LAYOUT_CSV + ")"),
                mapSummary, mapTable, reload,
                routeTitle, new HBox(8, fromBox, toBox, findRoute), routeResult);
        VBox.setVgrow(mapTable, Priority.ALWAYS);
        setPadding(new Insets(12));

        model.addListener(this::refresh);
        refresh();
    }

    private void refresh() {
        HospitalGraph graph = model.graph();
        List<MapRow> rows = new ArrayList<>();
        for (String location : graph.getLocations()) {
            rows.add(new MapRow(location, graph.neighborCount(location), graph.describeNeighbors(location)));
        }
        mapData.setAll(rows);
        mapSummary.setText("Locations: " + graph.locationCount()
                + "     Connections: " + graph.connectionCount());

        // Rebuild the dropdowns after a layout reload, keeping a still-valid selection.
        String from = fromBox.getValue();
        String to = toBox.getValue();
        List<String> names = new ArrayList<>(graph.getLocations());
        fromBox.getItems().setAll(names);
        toBox.getItems().setAll(names);
        if (names.contains(from)) fromBox.setValue(from);
        if (names.contains(to)) toBox.setValue(to);
    }

    private void findRoute() {
        String from = fromBox.getValue();
        String to = toBox.getValue();
        if (from == null || to == null) {
            showRoute("Pick a start and a destination.", false);
            return;
        }
        RoutingService.RouteResult result = new RoutingService(model.graph()).shortestPath(from, to);
        if (result.success()) {
            showRoute("Route: " + String.join(" -> ", result.route())
                    + "\nTotal weight: " + result.totalWeight(), true);
        } else {
            showRoute(result.errorMessage(), false);
        }
    }

    private void showRoute(String text, boolean ok) {
        routeResult.setText(text);
        routeResult.setStyle("-fx-font-weight: bold; -fx-text-fill: " + (ok ? "green" : "firebrick") + ";");
    }
}