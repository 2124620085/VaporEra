package com.vaporeora.vaporeoramod.content.animal;

import com.mojang.serialization.MapCodec;
import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModFluids;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.dries007.tfc.common.blockentities.BarrelBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * A one-slot butcher's block. Put a carcass on top, then cut it with a knife.
 * It is faster than cutting on the ground and has a chance to produce an extra
 * copy of each extracted item. Sneak with an empty hand to take the carcass back.
 */
public class ButcherBlock extends BaseEntityBlock
{
    public static final MapCodec<ButcherBlock> CODEC = simpleCodec(ButcherBlock::new);
    public static final BooleanProperty FILLED = BooleanProperty.create("filled");

    private static final VoxelShape SHAPE = Shapes.box(0.0, 0.0, 0.0, 1.0, 12.0 / 16.0, 1.0);

    public ButcherBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FILLED, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FILLED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new ButcherBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide)
        {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (be instanceof ButcherBlockEntity butcher)
            {
                butcher.serverTick();
            }
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
        Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (!(level.getBlockEntity(pos) instanceof ButcherBlockEntity butcher))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (CarcassItem.isCarcass(stack))
        {
            if (level.isClientSide)
            {
                return ItemInteractionResult.SUCCESS;
            }
            if (CarcassItem.isLootOnly(stack))
            {
                player.displayClientMessage(Component.translatable("tooltip.vaporeora.carcass.peel"), true);
                return ItemInteractionResult.SUCCESS;
            }
            if (butcher.hasCarcass())
            {
                player.displayClientMessage(Component.translatable("message.vaporeora.butcher_block.occupied"), true);
                return ItemInteractionResult.SUCCESS;
            }

            butcher.setCarcass(stack.copyWithCount(1));
            if (!player.getAbilities().instabuild)
            {
                stack.shrink(1);
            }
            level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8f, 1.0f);
            return ItemInteractionResult.SUCCESS;
        }

        if (!stack.is(ModTags.Items.KNIVES))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide)
        {
            return ItemInteractionResult.SUCCESS;
        }

        if (!butcher.hasCarcass())
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.butcher_block.empty"), true);
            return ItemInteractionResult.SUCCESS;
        }
        if (CarcassItem.isLootOnly(butcher.getCarcass()))
        {
            player.displayClientMessage(Component.translatable("tooltip.vaporeora.carcass.peel"), true);
            return ItemInteractionResult.SUCCESS;
        }
        if (CarcassItem.isRotten(butcher.getCarcass()))
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.butcher_block.rotten"), true);
            return ItemInteractionResult.SUCCESS;
        }
        if (player.getFoodData().getFoodLevel() < Config.CARCASS_MIN_HUNGER.get())
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.carcass.hungry"), true);
            return ItemInteractionResult.SUCCESS;
        }

        final ButcherBlockEntity.ButcherResult result = butcher.butcher(
            Butchering.efficiency(player, Config.CARCASS_BUTCHER_EFFICIENCY.get()));
        player.getFoodData().addExhaustion(Config.CARCASS_BUTCHER_EXHAUSTION.get().floatValue());

        level.playSound(null, pos, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.BLOCKS,
            0.75f, 0.8f + level.random.nextFloat() * 0.4f);
        if (level instanceof ServerLevel serverLevel)
        {
            serverLevel.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                8, 0.25, 0.2, 0.25, 0.02);
            if (result.blood() > 0)
            {
                Butchering.spawnBloodParticles(serverLevel, pos);
            }
        }

        if (!result.item().isEmpty())
        {
            if (level instanceof ServerLevel serverLevel)
            {
                CarcassBonus.popButcherBlockItem(serverLevel, pos.above(), stack, result.item());
                if (!CarcassBonus.isHide(result.item())
                    && level.random.nextFloat() < Config.CARCASS_BUTCHER_BONUS_CHANCE.get())
                {
                    Block.popResource(level, pos.above(), result.item().copy());
                }
                final ItemStack meat = CarcassBonus.meatCandidate(result.item(),
                    CarcassItem.getContents(butcher.getCarcass()));
                CarcassBonus.popTraitBonus(serverLevel, pos.above(), stack, result.item(), meat, serverLevel.random);
            }
        }

        stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        if (result.blood() > 0)
        {
            pushBlood(level, pos, result.blood());
        }
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ButcherBlockEntity butcher)
        {
            if (butcher.hasCarcass() && player.isShiftKeyDown())
            {
                final ItemStack carcass = butcher.getCarcass();
                CarcassItem.sanitizeCellarTraits(carcass);
                butcher.setCarcass(ItemStack.EMPTY);
                if (!player.getInventory().add(carcass))
                {
                    player.drop(carcass, false);
                }
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6f, 0.9f);
            }
            else if (butcher.hasCarcass())
            {
                final float decay = CarcassItem.getFreshness(butcher.getCarcass());
                player.displayClientMessage(Component.translatable("message.vaporeora.butcher_block.status",
                    butcher.getRemainingCount(), butcher.getBlood(),
                    Math.round(butcher.getProgressFraction() * 100),
                    Math.round((1f - decay) * 100f),
                    Component.translatable(CarcassFreshness.stageKey(CarcassFreshness.stage(decay)))), true);
            }
            else
            {
                player.displayClientMessage(Component.translatable("message.vaporeora.butcher_block.empty"), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * Try to push blood into fluid containers on the four sides and below. The
     * top is occupied by the carcass. Anything no container accepts is lost,
     * which is the intended "no container, no blood" rule.
     */
    private static void pushBlood(Level level, BlockPos pos, int amount)
    {
        int remaining = amount;
        for (Direction direction : new Direction[]{
            Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN})
        {
            if (remaining <= 0)
            {
                break;
            }

            final BlockPos neighborPos = pos.relative(direction);
            IFluidHandler handler = level.getCapability(
                Capabilities.FluidHandler.BLOCK, neighborPos, direction.getOpposite());

            // TFC barrels only expose their insert face on the top of a
            // vertical barrel (or the back of a horizontal one). Try both so a
            // barrel on any side of the butcher's block can receive blood.
            if (handler == null && level.getBlockEntity(neighborPos) instanceof BarrelBlockEntity barrel)
            {
                handler = barrel.getSidedFluidInventory(Direction.UP);
                if (handler == null)
                {
                    handler = barrel.getSidedFluidInventory(direction.getOpposite());
                }
            }

            if (handler == null)
            {
                continue;
            }

            final FluidStack blood = new FluidStack(ModFluids.BLOOD_SOURCE.get(), remaining);
            final int accepted = handler.fill(blood, IFluidHandler.FluidAction.EXECUTE);
            remaining -= accepted;
        }
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params)
    {
        final List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof ButcherBlockEntity butcher
            && butcher.hasCarcass())
        {
            final ItemStack carcass = butcher.getCarcass().copy();
            CarcassItem.sanitizeCellarTraits(carcass);
            drops.add(carcass);
        }
        return drops;
    }
}
