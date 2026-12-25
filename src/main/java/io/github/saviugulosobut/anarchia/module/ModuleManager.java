package io.github.saviugulosobut.anarchia.module;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.saviugulosobut.anarchia.AnarchiaClient;
import io.github.saviugulosobut.anarchia.config.Config;
import io.github.saviugulosobut.anarchia.modules.automation.AutoMiner;
import io.github.saviugulosobut.anarchia.modules.combat.AutoTotem;
import io.github.saviugulosobut.anarchia.modules.movement.MovementModules;
import io.github.saviugulosobut.anarchia.modules.performance.PerformanceModules;
import io.github.saviugulosobut.anarchia.modules.player.PlayerModules;
import io.github.saviugulosobut.anarchia.modules.render.RenderModules;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ModuleManager {
    public static final List<Module> MODULES = new ArrayList<>();
    private static final Set<Integer> HELD = new HashSet<>();

    public static void init() {
        MODULES.add(new AutoTotem());
        MODULES.add(new PlayerModules.AutoEat());
        MODULES.add(new AutoMiner());
        MODULES.add(new PlayerModules.AutoRespawn());
        MODULES.add(new MovementModules.Sprint());
        MODULES.add(new MovementModules.AutoWalk());
        MODULES.add(RenderModules.PLAYER_ESP);
        MODULES.add(new RenderModules.Fullbright());
        MODULES.add(RenderModules.HUD);
        MODULES.add(PerformanceModules.PARTICLES);
        MODULES.add(PerformanceModules.NO_WEATHER);
    }

    public static void tick(Minecraft mc) {
        PerformanceModules.newTick();
        if (mc.player == null || mc.level == null || mc.gameMode == null) return;
        for (Module m : MODULES) {
            if (m.key >= 0) {
                boolean down = InputConstants.isKeyDown(mc.getWindow().getWindow(), m.key);
                if (down && HELD.add(m.key) && mc.screen == null) {
                    m.setEnabled(!m.isEnabled());
                    Config.save();
                } else if (!down) {
                    HELD.remove(m.key);
                }
            }
            if (!m.isEnabled()) continue;
            try {
                m.tick(mc);
            } catch (Exception e) {
                AnarchiaClient.LOG.error("Módulo {} falhou e foi desligado", m.name, e);
                m.setEnabled(false);
            }
        }
    }

    public static void reset() { MODULES.forEach(Module::reset); }
}
