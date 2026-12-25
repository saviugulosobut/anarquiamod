package dev.anarchia;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import java.util.List;
import java.util.Map;

public final class Modules {
    public static final AutoMiner MINER = new AutoMiner();
    public static final BaseFinder FINDER = new BaseFinder();
    public static final Module PLAYER_ESP = new Module("PlayerESP", Module.Category.RENDER) {};
    public static final Module NO_WEATHER = new Module("NoWeather", Module.Category.PERFORMANCE) {};
    public static final Module NO_PARTICLES = new Module("NoParticles", Module.Category.PERFORMANCE) {};
    public static final Module SAFE_WALK = new Module("SafeWalk", Module.Category.MOVEMENT) {};
    public static final ParticleFilter PARTICLE_FILTER = new ParticleFilter();
    public static final Module NO_CLOUDS = new Module("SemNuvens", Module.Category.PERFORMANCE) {};
    public static final Module NO_ANIMATIONS = new Module("SemAnimacoes", Module.Category.PERFORMANCE) {};

    public static final List<Module> ALL = List.of(
        new Module("AutoTotem", Module.Category.COMBAT) {
            private int wait;

            {
                option("Vida", 36, 4, 36, 2);
                option("Atraso", 0, 0, 10, 1);
            }

            @Override public void tick(MinecraftClient mc) {
                var p = mc.player;
                if (p.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) { wait = val(1); return; }
                if (p.getHealth() + p.getAbsorptionAmount() > val(0)) return;
                if (wait > 0) { wait--; return; }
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
        new Combat.AutoWeapon(),
        new Combat.CrystalAssist(),
        new Combat.ArmorAlert(),
        new Combat.CombatHud(),
        new Module("Sprint", Module.Category.MOVEMENT) {
            @Override public void tick(MinecraftClient mc) {
                var p = mc.player;
                if (p.forwardSpeed > 0 && !p.horizontalCollision && !p.isSneaking() && !p.isUsingItem()
                        && p.getHungerManager().getFoodLevel() > 6) p.setSprinting(true);
            }
        },
        new Extras.AutoWalk(),
        SAFE_WALK,
        new Movement.AutoJump(),
        new Movement.ElytraHelper(),
        new Module("AutoRespawn", Module.Category.PLAYER) {
            @Override public void tick(MinecraftClient mc) {
                if (mc.player.isDead()) {
                    mc.player.requestRespawn();
                    mc.setScreen(null);
                }
            }
        },
        new Movement.AntiAfk(),
        new Movement.AutoTool(),
        new Movement.FastPlace(),
        new Movement.FastBreak(),
        new Movement.AutoReplenish(),
        new Movement.ItemSaver(),
        new Movement.DurabilityAlert(),
        MINER,
        new Inventory.AutoSell(),
        new Inventory.Manager(),
        FINDER,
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
        new Esp.EntityEsp(),
        new Esp.StorageEsp(),
        new Esp.BlockEsp(),
        new Esp.Nametags(),
        new Waypoints(),
        new AnarchyMode(),
        NO_WEATHER,
        NO_CLOUDS,
        NO_ANIMATIONS,
        NO_PARTICLES,
        PARTICLE_FILTER,
        Perf.ENTITY_CULL,
        Perf.BLOCK_CULL,
        Perf.HIDE_ITEMS,
        Perf.LIMIT,
        Perf.DYNAMIC
    );

    static {
        Map<String, String> desc = Map.ofEntries(
            Map.entry("AutoTotem", "Poe um totem na mao secundaria quando a vida fica ate o valor escolhido (36 = sempre)."),
            Map.entry("AutoArmor", "Veste a melhor armadura do inventario."),
            Map.entry("AutoWeapon", "Ao segurar ataque em um ser vivo, seleciona a melhor arma da hotbar."),
            Map.entry("CrystalAssist", "Quebra o cristal que esta na sua mira. Nao mira sozinho."),
            Map.entry("AvisoArmadura", "Avisa quando uma peca esta com pouca durabilidade."),
            Map.entry("CombatHUD", "Contadores, durabilidade da armadura e vida do alvo na mira."),
            Map.entry("Sprint", "Corre automaticamente ao andar para frente."),
            Map.entry("AutoWalk", "Mantem a tecla de andar pressionada."),
            Map.entry("SafeWalk", "Impede cair de beiradas sem precisar agachar."),
            Map.entry("AutoRespawn", "Renasce sozinho ao morrer."),
            Map.entry("AutoMiner", "Minera o que esta ao alcance. Nao anda: nos modos tunel, corredor e area, avance voce."),
            Map.entry("AutoSell", "Envia o comando de venda quando o inventario enche. So funciona se o servidor tiver o comando."),
            Map.entry("InvManager", "Joga fora os itens da lista. Poupa itens encantados ou renomeados."),
            Map.entry("BaseFinder", "Procura os blocos da lista nos chunks carregados e salva as coordenadas."),
            Map.entry("AutoEat", "Come quando ha fome e usa maca dourada com vida baixa."),
            Map.entry("Fullbright", "Visao noturna apenas no seu cliente."),
            Map.entry("PlayerESP", "Contorno nos jogadores carregados."),
            Map.entry("NoWeather", "Nao desenha chuva nem neve."),
            Map.entry("SemNuvens", "Nao desenha nuvens."),
            Map.entry("SemAnimacoes", "Congela texturas animadas (agua, lava, fogo)."),
            Map.entry("NoParticles", "Bloqueia particulas novas."),
            Map.entry("CullEntidades", "Nao desenha entidades alem da distancia (jogadores sempre aparecem)."),
            Map.entry("CullBlocos", "Nao desenha baus, placas etc. alem da distancia."),
            Map.entry("OcultarItens", "Nao desenha itens no chao alem da distancia."),
            Map.entry("LimitarPartic", "Limita particulas novas por tick."),
            Map.entry("DistDinamica", "Ajusta a distancia de renderizacao para buscar o FPS escolhido."));
        ALL.forEach(m -> m.desc = desc.getOrDefault(m.name, m.desc));
    }
}
