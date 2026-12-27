package com.cyberday1.neoenchants.mixin;

import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
//? if >=1.21.11 {
/*import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
*///?}

/** Wrap only our 1.21.1 attachment values before NeoForge reads compound children on 26.x. */
@Mixin(PlayerList.class)
public abstract class PlayerDataMixin {
    //? if >=1.21.11 {
    /*@Inject(method = "loadPlayerData", at = @At("RETURN"))
    private void neoenchants$upgradeAttachments(CallbackInfoReturnable<Optional<CompoundTag>> result) {
        result.getReturnValue().flatMap(tag -> tag.getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY)).ifPresent(data -> {
            if (data.get("neoenchants:stone_shape") instanceof StringTag shape) {
                CompoundTag wrapped = new CompoundTag();
                wrapped.put("id", shape);
                data.put("neoenchants:stone_shape", wrapped);
            }
            if (data.get("neoenchants:borrowed_night_vision") instanceof CompoundTag effect
                && effect.get("id") instanceof StringTag && !effect.contains("effect")) {
                CompoundTag wrapped = new CompoundTag();
                wrapped.put("effect", effect);
                data.put("neoenchants:borrowed_night_vision", wrapped);
            }
        });
    }
    *///?}
}
