package dev.anarchia.pvp;

public enum CombatState {
    IDLE("parado"), ACQUIRING_TARGET("procurando alvo"), PURSUING("perseguindo"),
    SWORD_COMBAT("espada"), CRYSTAL_COMBAT("cristal"), ANCHOR_COMBAT("anchor"),
    REPOSITIONING("seguindo perola"), RECOVERING("comendo"), RETREATING("recuando"),
    TARGET_LOST("alvo sumiu"), FINISHED("encerrado");

    public final String label;

    CombatState(String label) { this.label = label; }
}
