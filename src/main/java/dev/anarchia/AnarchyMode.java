package dev.anarchia;

import net.minecraft.client.MinecraftClient;
import java.util.ArrayList;
import java.util.List;

/** Um botao para ligar os filtros de desempenho uteis em anarquia. */
class AnarchyMode extends Module {
    private final List<Module> turnedOn = new ArrayList<>();
    private boolean applied;

    AnarchyMode() {
        super("ModoAnarchy", Category.PERFORMANCE);
        desc = "Liga culling, limite e filtro de particulas, sem nuvens e sem animacoes. Ao desligar, desfaz o que ligou.";
    }

    @Override public void tick(MinecraftClient mc) {
        if (applied) return;
        applied = true;
        for (Module m : List.of(Perf.ENTITY_CULL, Perf.BLOCK_CULL, Perf.HIDE_ITEMS, Perf.LIMIT,
                Modules.PARTICLE_FILTER, Modules.NO_CLOUDS, Modules.NO_ANIMATIONS)) {
            if (m.enabled) continue;
            m.setEnabled(true);
            turnedOn.add(m);
        }
        Config.save();
    }

    @Override public void onDisable(MinecraftClient mc) {
        turnedOn.forEach(m -> m.setEnabled(false));
        turnedOn.clear();
        applied = false;
    }
}
