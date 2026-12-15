package com.vaporeora.vaporeoramod.content.agriculture.compost;

import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import net.dries007.tfc.common.blockentities.rotation.RotationSinkBlockEntity;
import net.dries007.tfc.util.rotation.NetworkAction;
import net.dries007.tfc.util.rotation.SinkNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Vertical power input shared by both tower sizes. */
public final class CompostTowerPowerPort extends BlockEntity implements RotationSinkBlockEntity
{
    private static final float MIN_SPEED = 0.001f;
    private static final float REFERENCE_SPEED = 0.05f;
    private static final int MAX_SPEED_PERCENT = 200;
    private final SinkNode node;
    private boolean registered;

    public CompostTowerPowerPort(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.COMPOST_TOWER_POWER_PORT.get(), pos, state);
        node = new SinkNode(pos, Direction.UP) {};
    }

    @Override
    public SinkNode getRotationNode()
    {
        return node;
    }

    public boolean hasShaftModel()
    {
        return getBlockState().getValue(CompostTowerPartBlock.PART) == CompostTowerPartBlock.PORT;
    }

    private float lastAngle;

    public float shaftAngle(float partialTick)
    {
        if (node.rotation() != null) lastAngle = -getRotationAngle(partialTick);
        return lastAngle;
    }

    int speedPercent()
    {
        final var rotation = node.rotation();
        if (!registered || rotation == null || rotation.positiveSpeed() < MIN_SPEED)
        {
            return 0;
        }
        return Math.min(MAX_SPEED_PERCENT, Math.round(100 * rotation.positiveSpeed() / REFERENCE_SPEED));
    }

    @Override
    public void onLoad()
    {
        super.onLoad();
        register();
    }

    void register()
    {
        if (!registered && !isRemoved() && level != null && getBlockState().getValue(CompostTowerPartBlock.PART) != CompostTowerPartBlock.REAR)
        {
            performNetworkAction(NetworkAction.ADD);
            registered = true;
        }
    }

    @Override
    public void onChunkUnloaded()
    {
        unregister();
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved()
    {
        unregister();
        super.setRemoved();
    }

    private void unregister()
    {
        if (registered)
        {
            performNetworkAction(NetworkAction.REMOVE);
            registered = false;
        }
    }
}
