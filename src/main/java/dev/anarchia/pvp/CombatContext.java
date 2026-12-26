package dev.anarchia.pvp;

/** O que a maquina de estados precisa saber em um tick. */
public record CombatContext(boolean hasTarget, boolean hadTarget, boolean targetDead, boolean eating,
                            double health, double distance, boolean swordMode, double retreatBelow) {}
