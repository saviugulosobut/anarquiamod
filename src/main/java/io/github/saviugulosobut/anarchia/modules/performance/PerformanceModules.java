package io.github.saviugulosobut.anarchia.modules.performance;

import io.github.saviugulosobut.anarchia.module.Category;
import io.github.saviugulosobut.anarchia.module.Module;
import io.github.saviugulosobut.anarchia.module.Setting;

public final class PerformanceModules {
    public static final Limiter PARTICLES = new Limiter();
    public static final Module NO_WEATHER = new Module("No Weather", "Não desenha chuva nem neve", Category.PERFORMANCE) {};

    public static void newTick() { PARTICLES.used = 0; }

    public static class Limiter extends Module {
        private final Setting max = add(Setting.num("Máximo por tick", 40, 0, 500, 10));
        private int used;

        private Limiter() { super("Particle Limiter", "Limita partículas novas", Category.PERFORMANCE); }

        public boolean allow() { return !isEnabled() || used++ < max.asInt(); }
    }
}
