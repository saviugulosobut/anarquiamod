package dev.anarchia;

import net.minecraft.particle.ParticleEffect;
import net.minecraft.registry.Registries;

public class ParticleFilter extends Module {
    ParticleFilter() {
        super("FiltroPartic", Category.PERFORMANCE);
        choice("Explosoes", 1, "Mostrar", "Ocultar");
        choice("Fumaca", 1, "Mostrar", "Ocultar");
        choice("QuebraBloco", 1, "Mostrar", "Ocultar");
        choice("Pocoes", 0, "Mostrar", "Ocultar");
        desc = "Oculta so os tipos de particula escolhidos.";
    }

    public boolean hidesBlocks() {
        return enabled && val(2) == 1;
    }

    // fogos ficam de fora: o jogo usa a particula devolvida e quebraria com nulo
    public boolean hides(ParticleEffect effect) {
        if (!enabled) return false;
        var id = Registries.PARTICLE_TYPE.getId(effect.getType());
        if (id == null) return false;
        String path = id.getPath();
        return val(0) == 1 && (path.startsWith("explosion") || path.equals("poof"))
            || val(1) == 1 && path.endsWith("smoke")
            || val(3) == 1 && path.endsWith("effect");
    }
}
