package com.vaporeora.vaporeoramod.content.breath;

import java.util.List;
import java.util.UUID;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Controller for the oxygen tent. It owns the cylinder, expands the 5x5 shell,
 * tracks whether the flap door is closed and consumes the cylinder only while
 * a player is sealed inside. Breaking any shell block folds the whole tent
 * back into its kit.
 */
public class OxygenTentBlockEntity extends BlockEntity
{
    private ItemStack cylinder = ItemStack.EMPTY;
    private int deployTicks;
    private UUID deployer;
    private boolean deployed;
    private boolean sealed;
    private boolean collapsing;
    private Direction facing = Direction.NORTH;

    public OxygenTentBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.OXYGEN_TENT.get(), pos, state);
        updateFacing();
    }

    public void serverTick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }

        if (deployTicks > 0)
        {
            if (deployTicks % 20 == 0)
            {
                notifyDeployer(Component.translatable("message.vaporeora.oxygen_tent.deploying",
                    deployTicks / 20));
            }
            deployTicks--;
            if (deployTicks <= 0)
            {
                deploy();
            }
        }

        if (deployed && level.getGameTime() % 20 == 0)
        {
            refreshSealed();
            if (sealed && hasPlayerInside())
            {
                consumeAir();
            }
        }
    }

    public boolean hasCylinder()
    {
        return !cylinder.isEmpty();
    }

    public boolean isDeployed()
    {
        return deployed;
    }

    public boolean isSealed()
    {
        return sealed;
    }

    public Component insertCylinder(ItemStack stack, ServerPlayer player)
    {
        if (!cylinder.isEmpty())
        {
            return Component.translatable("message.vaporeora.oxygen_tent.cylinder_present");
        }
        if (!(stack.getItem() instanceof GasCylinderItem))
        {
            return Component.translatable("message.vaporeora.oxygen_tent.needs_cylinder");
        }

        cylinder = stack.copyWithCount(1);
        stack.shrink(1);
        setChanged();
        if (deployTicks > 0)
        {
            return Component.translatable("message.vaporeora.oxygen_tent.deploying",
                Math.max(1, Math.round(deployTicks / 20.0F)));
        }
        if (!deployed)
        {
            return startDeployment(player);
        }
        return Component.translatable("message.vaporeora.oxygen_tent.cylinder_inserted");
    }

    public ItemStack removeCylinder()
    {
        final ItemStack removed = cylinder;
        cylinder = ItemStack.EMPTY;
        setChanged();
        return removed;
    }

    public Component startDeployment(ServerPlayer player)
    {
        if (!(cylinder.getItem() instanceof GasCylinderItem))
        {
            return Component.translatable("message.vaporeora.oxygen_tent.needs_cylinder");
        }
        if (deployed)
        {
            return Component.translatable("message.vaporeora.oxygen_tent.already_deployed");
        }
        if (deployTicks > 0)
        {
            return Component.translatable("message.vaporeora.oxygen_tent.deploying",
                Math.max(1, Math.round(deployTicks / 20.0F)));
        }

        deployTicks = Math.max(20, (int) Math.round(Config.OXYGEN_TENT_DEPLOY_SECONDS.get() * 20.0));
        deployer = player.getUUID();
        setChanged();
        return Component.translatable("message.vaporeora.oxygen_tent.deploying",
            Math.max(1, Math.round(deployTicks / 20.0F)));
    }

    public Component status()
    {
        if (!deployed)
        {
            return Component.translatable("message.vaporeora.oxygen_tent.not_deployed");
        }
        if (!sealed)
        {
            return Component.translatable("message.vaporeora.oxygen_tent.open");
        }
        final int air = cylinder.getItem() instanceof GasCylinderItem ? GasCylinderItem.getAir(cylinder) : 0;
        final int perSecond = airPerSecond();
        final int seconds = air / Math.max(1, perSecond);
        return Component.translatable("message.vaporeora.oxygen_tent.status",
            getBand().displayName(), seconds);
    }

    public BreathEnvironment getBand()
    {
        final int air = cylinder.getItem() instanceof GasCylinderItem ? GasCylinderItem.getAir(cylinder) : 0;
        final float fraction = air / (float) GasCylinderItem.MAX_AIR;
        if (fraction > Config.OXYGEN_TENT_SAFE_FRACTION.get())
        {
            return BreathEnvironment.SAFE;
        }
        if (fraction > Config.OXYGEN_TENT_LOW_FRACTION.get())
        {
            return BreathEnvironment.LOW;
        }
        return BreathEnvironment.ANOXIC;
    }

    public boolean contains(Vec3 pos)
    {
        return deployed && TentLayout.interior(worldPosition).contains(pos);
    }

    public boolean isShellPosition(BlockPos pos)
    {
        if (!deployed)
        {
            return false;
        }
        for (BlockPos shell : TentLayout.shellPositions(worldPosition, facing))
        {
            if (shell.equals(pos))
            {
                return true;
            }
        }
        return false;
    }

    public void refreshSealed()
    {
        if (!deployed || level == null || level.isClientSide)
        {
            return;
        }
        updateFacing();
        for (BlockPos pos : TentLayout.shellPositions(worldPosition, facing))
        {
            if (!level.isLoaded(pos))
            {
                // Never collapse a tent just because an adjacent chunk is not
                // loaded yet; the next check will run once it is.
                return;
            }
            final BlockState state = level.getBlockState(pos);
            if (!state.is(ModBlocks.TENT_WALL.get()) && !state.is(ModBlocks.TENT_DOOR.get()))
            {
                collapse(null, true, true);
                return;
            }
        }

        boolean doorsClosed = true;
        for (BlockPos pos : TentLayout.doorPositions(worldPosition, facing))
        {
            final BlockState state = level.getBlockState(pos);
            if (!state.is(ModBlocks.TENT_DOOR.get()) || state.getValue(TentDoorBlock.OPEN))
            {
                doorsClosed = false;
                break;
            }
        }
        sealed = doorsClosed;
    }

    private void deploy()
    {
        if (!(cylinder.getItem() instanceof GasCylinderItem))
        {
            deployTicks = 0;
            return;
        }
        if (!(level instanceof ServerLevel serverLevel))
        {
            deployTicks = 0;
            return;
        }
        updateFacing();
        if (!canDeploy())
        {
            deployTicks = 0;
            return;
        }

        final List<BlockPos> doors = TentLayout.doorPositions(worldPosition, facing);
        for (BlockPos pos : TentLayout.shellPositions(worldPosition, facing))
        {
            final BlockState shell = doors.contains(pos)
                ? ModBlocks.TENT_DOOR.get().defaultBlockState()
                : ModBlocks.TENT_WALL.get().defaultBlockState();
            level.setBlock(pos, shell, Block.UPDATE_ALL);
        }
        deployed = true;
        sealed = true;
        deployTicks = 0;
        TentManager.register(serverLevel, this);
        setChanged();
        deployer = null;
    }

    private boolean canDeploy()
    {
        if (level == null)
        {
            return false;
        }
        for (int dx = -2; dx <= 2; dx++)
        {
            for (int dz = -2; dz <= 2; dz++)
            {
                final BlockPos ground = worldPosition.offset(dx, -1, dz);
                if (!level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP))
                {
                    return false;
                }
            }
        }
        for (int dx = -2; dx <= 2; dx++)
        {
            for (int dz = -2; dz <= 2; dz++)
            {
                for (int dy = 0; dy <= 3; dy++)
                {
                    if (dx == 0 && dz == 0 && dy == 0)
                    {
                        continue;
                    }
                    if (!level.getBlockState(worldPosition.offset(dx, dy, dz)).isAir())
                    {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private void consumeAir()
    {
        if (!(cylinder.getItem() instanceof GasCylinderItem))
        {
            return;
        }
        final int air = GasCylinderItem.getAir(cylinder);
        if (air <= 0)
        {
            return;
        }
        GasCylinderItem.setAir(cylinder, Math.max(0, air - airPerSecond()));
        setChanged();
    }

    private int airPerSecond()
    {
        final int seconds = Math.max(1, Config.OXYGEN_CYLINDER_TENT_SECONDS.get());
        return Math.max(1, Math.round(GasCylinderItem.MAX_AIR / (float) seconds));
    }

    private boolean hasPlayerInside()
    {
        if (!(level instanceof ServerLevel serverLevel))
        {
            return false;
        }
        final AABB area = TentLayout.interior(worldPosition);
        for (ServerPlayer player : serverLevel.getEntitiesOfClass(ServerPlayer.class, area))
        {
            if (!player.isSpectator() && area.contains(player.position()))
            {
                return true;
            }
        }
        return false;
    }

    public void collapse(Player player, boolean removeController, boolean dropKit)
    {
        if (collapsing)
        {
            return;
        }
        collapsing = true;
        if (level instanceof ServerLevel serverLevel)
        {
            updateFacing();
            for (BlockPos pos : TentLayout.shellPositions(worldPosition, facing))
            {
                final BlockState state = level.getBlockState(pos);
                if (state.is(ModBlocks.TENT_WALL.get()) || state.is(ModBlocks.TENT_DOOR.get()))
                {
                    level.removeBlock(pos, false);
                }
            }
            TentManager.unregister(serverLevel, worldPosition);
        }

        final ItemStack cylinderStack = cylinder;
        cylinder = ItemStack.EMPTY;
        deployed = false;
        sealed = false;
        deployTicks = 0;
        deployer = null;

        if (!cylinderStack.isEmpty())
        {
            giveOrDrop(player, cylinderStack);
        }
        if (dropKit)
        {
            giveOrDrop(player, new ItemStack(ModItems.OXYGEN_TENT.get()));
        }
        if (removeController && level != null)
        {
            level.removeBlock(worldPosition, false);
        }
        collapsing = false;
        setChanged();
    }

    private void giveOrDrop(Player player, ItemStack stack)
    {
        if (player != null)
        {
            if (!player.getInventory().add(stack))
            {
                player.drop(stack, false);
            }
        }
        else if (level != null)
        {
            Block.popResource(level, worldPosition, stack);
        }
    }

    private void notifyDeployer(Component message)
    {
        if (deployer == null || !(level instanceof ServerLevel serverLevel) || serverLevel.getServer() == null)
        {
            return;
        }
        final ServerPlayer player = serverLevel.getServer().getPlayerList().getPlayer(deployer);
        if (player != null)
        {
            player.displayClientMessage(message, true);
        }
    }

    private void updateFacing()
    {
        final BlockState state = getBlockState();
        if (state.hasProperty(OxygenTentBlock.FACING))
        {
            facing = state.getValue(OxygenTentBlock.FACING);
        }
    }

    @Override
    public void onLoad()
    {
        super.onLoad();
        updateFacing();
        if (deployed && level instanceof ServerLevel serverLevel)
        {
            TentManager.register(serverLevel, this);
        }
    }

    @Override
    public void setRemoved()
    {
        if (level instanceof ServerLevel serverLevel)
        {
            TentManager.unregister(serverLevel, worldPosition);
        }
        super.setRemoved();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.put("Cylinder", cylinder.saveOptional(registries));
        tag.putInt("DeployTicks", deployTicks);
        tag.putBoolean("Deployed", deployed);
        tag.putBoolean("Sealed", sealed);
        if (deployer != null)
        {
            tag.putUUID("Deployer", deployer);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        cylinder = ItemStack.parseOptional(registries, tag.getCompound("Cylinder"));
        deployTicks = tag.getInt("DeployTicks");
        deployed = tag.getBoolean("Deployed");
        sealed = tag.getBoolean("Sealed");
        deployer = tag.hasUUID("Deployer") ? tag.getUUID("Deployer") : null;
        updateFacing();
    }
}
