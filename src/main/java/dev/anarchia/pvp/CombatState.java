package dev.anarchia.pvp;

public enum CombatState {
    IDLE("parado"),
    ACQUIRING_TARGET("procurando alvo"),
    PURSUING("perseguindo"),
    SWORD_COMBAT("espada"),
    CRYSTAL_COMBAT("cristal"),
    RECOVERING("comendo"),
    RETREATING("recuando"),
    TARGET_LOST("alvo perdido"),
    FINISHED("fim");

    public final String label;

    CombatState(String label) {
        this.label = label;
    }

    public boolean fighting() {
        return this == SWORD_COMBAT || this == CRYSTAL_COMBAT;
    }
}
