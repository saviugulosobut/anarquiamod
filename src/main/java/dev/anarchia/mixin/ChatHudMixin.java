package dev.anarchia.mixin;

import dev.anarchia.Modules;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

@Mixin(ChatHud.class)
public class ChatHudMixin {
    @ModifyVariable(method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
        at = @At("HEAD"), argsOnly = true)
    private Text anarchia$timestamp(Text message) {
        if (!Modules.CHAT_TIME.enabled) return message;
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        return Text.empty().append(Text.literal("[" + time + "] ").formatted(Formatting.GRAY)).append(message);
    }
}
