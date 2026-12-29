package com.cyberday1.neoenchants.mixin;

//? if >=1.21.11 {
/*import net.minecraft.world.entity.EntityReference;
*///?} else {
import java.util.UUID;
//?}
import net.minecraft.world.entity.item.ItemEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemEntity.class)
public interface ItemEntityAccessor {
    @Accessor("pickupDelay")
    int neoenchants$pickupDelay();

    /** An offline thrower still owns its metadata even though getOwner() cannot resolve it. */
    @Accessor("thrower")
    //? if >=1.21.11 {
    /*@Nullable EntityReference<?> neoenchants$thrower();
    *///?} else {
    @Nullable UUID neoenchants$thrower();
    //?}
}
