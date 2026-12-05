package com.vaporeora.vaporeoramod.content.trade;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.tags.BlockTags;

public final class TradeShopLayout
{
    private static final int HALF_WIDTH = 3;
    private static final int SHOP_BACK = 4;
    private static final int WAREHOUSE_BACK = 7;

    record Part(int x, int y, int back, Kind kind)
    {
        BlockPos at(BlockPos core, Direction front)
        {
            return core.relative(front.getClockWise(), x).relative(front.getOpposite(), back).above(y);
        }
    }

    public enum Kind
    {
        FLOOR, POST, ROOF, CHEST, COUNTER, SHELF, JAR_CABINET, RACK, CRATE, ENTRY;

        boolean matches(BlockState state, Level level, BlockPos pos)
        {
            final Block block = state.getBlock();
            final var id = BuiltInRegistries.BLOCK.getKey(block);
            final String path = id.getPath();
            return switch (this)
            {
                case FLOOR -> state.is(BlockTags.PLANKS) || path.startsWith("wood/planks/");
                case POST -> state.is(BlockTags.LOGS) || path.startsWith("wood/log/")
                    || path.startsWith("wood/wood/") || path.startsWith("wood/stripped_log/")
                    || path.startsWith("wood/stripped_wood/");
                case ROOF -> state.is(BlockTags.WOODEN_SLABS) || state.is(BlockTags.WOODEN_STAIRS)
                    || state.is(BlockTags.PLANKS) || path.equals("thatch") || path.equals("tiles")
                    || path.startsWith("wood/planks/") || path.equals("tile_bricks") || path.equals("tile_brick_slab") || path.equals("tile_brick_stairs");
                case CHEST -> block instanceof ChestBlock || path.startsWith("wood/chest/")
                    || path.startsWith("wood/trapped_chest/");
                case COUNTER -> id.getNamespace().equals("firmalife") && path.endsWith("_countertop");
                case SHELF -> path.startsWith("wood/food_shelf/") || path.startsWith("wood/wine_shelf/")
                    || path.startsWith("wood/shelf/");
                case JAR_CABINET -> path.startsWith("wood/jarbnet/");
                case RACK -> id.getNamespace().equals("tfc") && (path.equals("barrel_rack")
                    || path.startsWith("wood/barrel/") && state.getValue(net.dries007.tfc.common.blocks.TFCBlockStateProperties.RACK));
                case CRATE -> path.startsWith("wood/crate/") || block instanceof BarrelBlock
                    || path.startsWith("wood/barrel/") || CHEST.matches(state, level, pos);
                case ENTRY -> state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
            };
        }

        String key() { return "trade.vaporeora.shop.part." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    private static final List<Part> COPPER;
    private static final List<Part> IRON;
    private static final List<Part> STEEL;

    static
    {
        final var parts = new ArrayList<Part>();
        deck(parts, 0, SHOP_BACK);
        posts(parts, 0);
        posts(parts, 4);
        parts.add(new Part(0, -1, -1, Kind.FLOOR));
        parts.add(new Part(0, 0, -1, Kind.ENTRY));
        parts.add(new Part(0, 1, -1, Kind.ENTRY));
        parts.add(new Part(-2, 0, 3, Kind.CHEST));
        parts.add(new Part(2, 0, 3, Kind.CHEST));
        parts.add(new Part(-1, 0, 0, Kind.COUNTER));
        parts.add(new Part(1, 0, 0, Kind.COUNTER));
        COPPER = List.copyOf(parts);

        parts.add(new Part(-2, 0, 4, Kind.RACK));
        parts.add(new Part(2, 0, 4, Kind.JAR_CABINET));
        parts.add(new Part(-2, 1, 3, Kind.SHELF));
        parts.add(new Part(2, 1, 3, Kind.SHELF));
        IRON = List.copyOf(parts);

        deck(parts, SHOP_BACK + 1, WAREHOUSE_BACK);
        posts(parts, 7);
        parts.add(new Part(-2, 0, 6, Kind.RACK));
        parts.add(new Part(2, 0, 6, Kind.RACK));
        parts.add(new Part(-2, 0, 7, Kind.CRATE));
        parts.add(new Part(2, 0, 7, Kind.CRATE));
        STEEL = List.copyOf(parts);
    }

    private static void deck(List<Part> parts, int from, int to)
    {
        for (int back = from; back <= to; back++)
            for (int x = -HALF_WIDTH; x <= HALF_WIDTH; x++)
            {
                parts.add(new Part(x, -1, back, Kind.FLOOR));
                parts.add(new Part(x, 3, back, Kind.ROOF));
            }
    }

    static Iterable<BlockPos> interior(BlockPos core, Direction front, TradeTier tier)
    {
        final int back = tier == TradeTier.STEEL ? WAREHOUSE_BACK : SHOP_BACK;
        final Direction right = front.getClockWise();
        return BlockPos.betweenClosed(core.relative(right, -HALF_WIDTH),
            core.relative(right, HALF_WIDTH).relative(front.getOpposite(), back).above(2));
    }

    private static void posts(List<Part> parts, int back)
    {
        for (int y = 0; y < 3; y++)
        {
            parts.add(new Part(-3, y, back, Kind.POST));
            parts.add(new Part(3, y, back, Kind.POST));
        }
    }

    static Part missing(Level level, BlockPos core, Direction front, TradeTier tier)
    {
        for (Part part : parts(tier))
        {
            final BlockPos pos = part.at(core, front);
            if (!level.hasChunkAt(pos) || !part.kind().matches(level.getBlockState(pos), level, pos)) return part;
        }
        return null;
    }

    public static void previewMissing(Level level, BlockPos core, BlockState shop, BiConsumer<BlockPos, Kind> marker)
    {
        if (!(shop.getBlock() instanceof TradePostBlock block)) return;
        final Direction front = shop.getValue(BlockStateProperties.HORIZONTAL_FACING);
        for (Part part : parts(TradePromotion.next(block.tier())))
        {
            final BlockPos pos = part.at(core, front);
            if (level.hasChunkAt(pos) && !part.kind().matches(level.getBlockState(pos), level, pos))
                marker.accept(pos, part.kind());
        }
    }

    private static List<Part> parts(TradeTier tier)
    {
        return switch (tier)
        {
            case WILD -> List.of();
            case COPPER -> COPPER;
            case IRON -> IRON;
            case STEEL -> STEEL;
        };
    }
}
