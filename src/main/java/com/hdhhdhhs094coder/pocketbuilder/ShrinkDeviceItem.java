package com.hdhhdhhs094coder.pocketbuilder;

import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

public final class ShrinkDeviceItem extends Item {
    private static final double[] SCALES = {1.0, 0.25, 0.125};

    public ShrinkDeviceItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!world.isClient) {
            double current = user.getAttributeValue(EntityAttributes.GENERIC_SCALE);
            int next = current >= 0.99 ? 1 : current >= 0.2 ? 2 : 0;
            double scale = SCALES[next];
            setAttribute(user, EntityAttributes.GENERIC_SCALE, scale);
            setAttribute(user, EntityAttributes.GENERIC_STEP_HEIGHT, 0.6 * scale);
            setAttribute(user, EntityAttributes.PLAYER_BLOCK_INTERACTION_RANGE, 4.5 * scale);
            user.sendMessage(Text.literal("Scale: " + scale + "x"), true);
            world.playSound(null, user.getBlockPos(), SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,
                    SoundCategory.PLAYERS, 0.35F, scale < 1.0 ? 1.35F : 1.0F);
        }
        return TypedActionResult.success(stack, world.isClient);
    }

    private static void setAttribute(PlayerEntity player, RegistryEntry<EntityAttribute> attribute, double value) {
        EntityAttributeInstance instance = player.getAttributeInstance(attribute);
        if (instance != null) instance.setBaseValue(value);
    }
}
