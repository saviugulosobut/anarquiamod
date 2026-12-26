# Autonomous PvP Engine: auditoria (base: main e764d7d)

Lidos: AutoPlay, Anarchia, Module, Modules, Combat, Walker, Inventory, Extras, AutoTotem, Config,
Movement, build.gradle, workflow e os mixins NetworkHandler, MinecraftClient, PlayerEntity e Mouse.
Os demais arquivos e mixins (tela, HUD, ESP, desempenho) nao foram auditados.

## Existe e funciona pelo codigo (nao testado no jogo)
- Modulos, config em JSON, AutoTotem, AutoArmor, AutoEat, AutoWeapon.
- AutoPlay: marcar alvo, andar em linha reta, obsidiana, cristal, espada.

## Problemas e limites
1. Dano do cristal e bruto: ignora armadura, encantamentos, resistencia e absorcao. MinVida e o unico freio
   contra se matar.
2. Alcance fixo de 4.5 para tudo; no vanilla o alcance de entidade (cristal) e 3 e o de bloco 4.5.
3. Sem checagem de linha de visao antes de quebrar ou colocar cristal.
4. Movimento e linha reta com desvio lateral: sem pathfinding; so confere o chao 1 bloco a frente.
5. AutoPlay ligava AutoTotem e AutoEat e nao devolvia o estado (corrigido).
6. Possiveis conflitos de slot com AutoWeapon, AutoTool, ItemSaver, AutoReplenish e InvManager.
7. Sem anchor e sem rastreio de perola.
8. Nao havia testes.

## Fases
Feitas nesta branch: 1 (auditoria), 2 (maquina de estados) e 3 (alvo e rastreamento).
Falta: 4 movimento com A*, 5 espada/cristal/anchor, 6 perola, 7 inventario, 8 HUD/config, 9-10 testes no jogo.
