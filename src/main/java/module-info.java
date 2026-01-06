/**
 * Module descriptor for the University Exam Manager application.
 *
 * Responsibilities:
 * - Declare JavaFX and JDBC dependencies
 * - Allow FXML loader to reflect into controller and model packages
 * - Export application packages for use across the project
 *
 * Notes:
 * - `opens` is required for reflection in JavaFX (FXML injects controllers)
 * - `exports` makes packages visible to other modules in the system
 *
 * @author Sondre Hall Jenssen
 */
module university.exam.manager {

    // JavaFX modules used in this project
    requires javafx.base;      // FXCollections, properties, etc.
    requires javafx.graphics;  // Application, Stage, Scene, Parent
    requires javafx.controls;  // Controls (TableView, Button, Label, ...)
    requires javafx.fxml;      // FXMLLoader for .fxml files

    // JDBC API for database connectivity
    requires java.sql;

    // FXML needs reflective access to controllers
    opens ui to javafx.fxml;

    // Optional: if any FXML references classes in ui.components later
    // (safe to include now; harmless otherwise)
    opens ui.components to javafx.fxml;

    // For TableView bindings on records/POJOs (safe to keep)
    opens model to javafx.base;

    // Exports (keep as you had them)
    exports app;
    exports ui;
    exports ui.components; // so other modules could import the toolbar if needed
    exports model;
    exports dao;
    exports dao.impl;
    exports auth;
    exports db;
    exports util;
    exports service;
}
