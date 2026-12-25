package io.github.saviugulosobut.anarchia.module;

public enum Category {
    COMBAT("Combat"), MOVEMENT("Movement"), PLAYER("Player"), AUTOMATION("Automation"),
    RENDER("Render"), PERFORMANCE("Performance");

    public final String label;

    Category(String label) { this.label = label; }
}
