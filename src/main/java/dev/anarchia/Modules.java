package dev.anarchia;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import java.util.List;

public final class Modules {
    public static final AutoMiner MINER = new AutoMiner();
    public static final Module PLAYER_ESP = new Module("PlayerESP", Module.Category.RENDER) {};
    public static final Module NO_WEATHER = new Module("NoWeather", Module.Category.PERFORMANCE) {};
    public static final Module NO_PARTICLES = new Module("NoParticles", Module.Category.PERFORMANCE) {};

    public static final List<Module> ALL = List.of(
        new Module("AutoTotem", Module.Category.COMBAT) {
            @Override public void tick(MinecraftClient mc) {
                var p = mc.player;
                if (p.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) return;
                if (p.currentScreenHandler != p.playerScreenHandler || !p.currentScreenHandler.getCursorStack().isEmpty()) return;
                for (int i = 0; i < 36; i++) {
                    if (!p.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING)) continue;
                    // slot 40 = mao secundaria
                    mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, i < 9 ? i + 36 : i, 40, SlotActionType.SWAP, p);
                    return;
                }
            }
        },
        new Extras.AutoArmor(),
        new Module("Sprint", Module.Category.MOVEMENT) {
            @Override public void tick(MinecraftClient mc) {
                var p = mc.player;
                if (p.forwardSpeed > 0 && !p.horizontalCollision && !p.isSneaking() && !p.isUsingItem()
                        && p.getHungerManager().getFoodLevel() > 6) p.setSprinting(true);
            }
        },
        new Extras.AutoWalk(),
        new Module("AutoRespawn", Module.Category.PLAYER) {
            @Override public void tick(MinecraftClient mc) {
                if (mc.player.isDead()) {
                    mc.player.requestRespawn();
                    mc.setScreen(null);
                }
            }
        },
        MINER,
        new Extras.AutoEat(),
        new Module("Fullbright", Module.Category.RENDER) {
            @Override public void tick(MinecraftClient mc) {
                var current = mc.player.getStatusEffect(StatusEffects.NIGHT_VISION);
                if (current == null) mc.player.addStatusEffect(
                    new StatusEffectInstance(StatusEffects.NIGHT_VISION, StatusEffectInstance.INFINITE, 0, false, false, false));
            }
            @Override public void onDisable(MinecraftClient mc) {
                if (mc.player == null) return;
                var current = mc.player.getStatusEffect(StatusEffects.NIGHT_VISION);
                if (current != null && current.isInfinite()) mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
            }
        },
        PLAYER_ESP,
        NO_WEATHER,
        NO_PARTICLES,
        Perf.ENTITY_CULL,
        Perf.BLOCK_CULL,
        Perf.HIDE_ITEMS,
        Perf.LIMIT,
        Perf.DYNAMIC
    );
}
