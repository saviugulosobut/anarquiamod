package dev.anarchia.pvp;

public record PvpSettings(int range, int delay, int minHealth, int mode, int priority, int retreatBelow,
                          boolean automatic, boolean pathfinding, boolean pearls, int minDamage,
                          int maxSelfDamage, String friends) {}
