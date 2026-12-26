package dev.anarchia.pvp;

/** Testes da parte que nao depende do Minecraft. */
public final class LogicTest {
    private static int count;

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        count++;
    }

    private static CombatState next(CombatState from, boolean visible, boolean dead, double distance, float health,
                                    boolean canCrystal) {
        return Decision.next(from, new Decision.Situation(visible, dead, false, distance, health, 10, false,
            Decision.AUTO, canCrystal, false));
    }

    public static void main(String[] args) {
        check(next(CombatState.IDLE, true, true, 3, 20, true) == CombatState.FINISHED, "morto");
        check(next(CombatState.IDLE, false, false, 0, 20, true) == CombatState.TARGET_LOST, "sumiu");
        check(next(CombatState.IDLE, true, false, 20, 20, true) == CombatState.PURSUING, "longe");
        check(next(CombatState.IDLE, true, false, 4, 20, true) == CombatState.CRYSTAL_COMBAT, "cristal");
        check(next(CombatState.IDLE, true, false, 4, 20, false) == CombatState.SWORD_COMBAT, "espada");
        check(next(CombatState.SWORD_COMBAT, true, false, 7, 20, false) == CombatState.SWORD_COMBAT, "histerese");
        check(next(CombatState.IDLE, true, false, 4, 8, true) == CombatState.RETREATING, "recua");
        check(next(CombatState.RETREATING, true, false, 4, 12, true) == CombatState.RETREATING, "segue recuando");

        check(Damage.raw(0, 1, 6) == 85, "dano maximo do cristal");
        check(Damage.raw(13, 1, 6) == 0, "fora do raio");
        check(Math.abs(Damage.mitigate(20, 20, 8, 0, 0) - 8) < 0.001, "armadura");
        check(Math.abs(Damage.mitigate(100, 0, 0, 0, 40) - 20) < 0.001, "limite de protecao");
        check(Damage.scale(10, 3) == 15, "dificil");
        check(Damage.score(20, 9, 6, 8, 20) == 0, "dano proprio acima do limite");
        check(Damage.score(20, 7, 6, 8, 10) == 0, "mataria quase");
        check(Damage.score(20, 4, 6, 8, 20) == 18, "bom");

        // chao plano em y=0, com parede em x=3 para z de -3 a 3
        PathPlanner.Grid wall = new PathPlanner.Grid() {
            public boolean free(int x, int y, int z) { return y >= 1 && !(x == 3 && Math.abs(z) <= 3 && y <= 3); }
            public boolean standable(int x, int y, int z) { return y == 1 && free(x, y, z); }
        };
        var path = PathPlanner.find(wall, new PathPlanner.Point(0, 1, 0), new PathPlanner.Point(6, 1, 0), 0, 900);
        check(!path.isEmpty() && path.get(path.size() - 1).equals(new PathPlanner.Point(6, 1, 0)), "chega");
        check(path.stream().noneMatch(p -> p.x() == 3 && Math.abs(p.z()) <= 3), "contorna a parede");
        PathPlanner.Grid nothing = new PathPlanner.Grid() {
            public boolean free(int x, int y, int z) { return false; }
            public boolean standable(int x, int y, int z) { return false; }
        };
        check(PathPlanner.find(nothing, new PathPlanner.Point(0, 1, 0), new PathPlanner.Point(6, 1, 0), 0, 900)
            .isEmpty(), "sem caminho");
        System.out.println(count + " verificacoes ok");
    }
}
