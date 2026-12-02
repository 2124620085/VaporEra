package com.vaporeora.vaporeoramod.worldgen;

import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.blockentities.LampBlockEntity;
import net.dries007.tfc.common.blocks.CharcoalPileBlock;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.blocks.devices.LampBlock;
import net.dries007.tfc.common.blocks.rock.Rock.BlockType;
import net.dries007.tfc.common.blocks.wood.Wood;
import net.dries007.tfc.config.TFCConfig;
import net.dries007.tfc.util.Metal;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class MetallurgyCourt extends StructurePiece {
    public static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, vaporeora.MODID);
    private static final DeferredHolder<StructurePieceType, StructurePieceType> TYPE =
        PIECES.register("metallurgy_court", () -> (context, tag) -> new MetallurgyCourt(tag));
    private static final ResourceKey<LootTable> MAIN_LOOT = loot("chests/wootz_metallurgy");
    private static final ResourceKey<LootTable> SUPPLIES = loot("chests/wootz_metallurgy_supplies");
    private static final int HALF_WIDTH = 8;
    private static final int DEPTH = 17;
    private final BlockPos entrance;
    private final Direction inward;

    MetallurgyCourt(BlockPos entrance, Direction inward) {
        super(TYPE.get(), 0, BoundingBox.fromCorners(
            project(entrance, inward, -HALF_WIDTH, -4, 0),
            project(entrance, inward, HALF_WIDTH, 9, DEPTH)));
        this.entrance = entrance;
        this.inward = inward;
    }

    private MetallurgyCourt(CompoundTag tag) {
        super(TYPE.get(), tag);
        entrance = BlockPos.of(tag.getLong("Entrance"));
        inward = Direction.from2DDataValue(tag.getInt("Inward"));
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putLong("Entrance", entrance.asLong());
        tag.putInt("Inward", inward.get2DDataValue());
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
        RandomSource random, BoundingBox clip, ChunkPos chunk, BlockPos pivot) {
        for (int across = -HALF_WIDTH; across <= HALF_WIDTH; across++) {
            for (int depth = 0; depth <= DEPTH; depth++) {
                BlockPos floor = at(across, 0, depth);
                if (!clip.isInside(floor)) continue;
                var rock = CityRockProcessor.surfaceRock(level, floor);
                BlockState brick = rock.getBlock(BlockType.BRICKS).get().defaultBlockState();
                BlockState smooth = rock.getBlock(BlockType.SMOOTH).get().defaultBlockState();
                BlockState carved = rock.getBlock(BlockType.CHISELED).get().defaultBlockState();
                BlockState moss = rock.getBlock(BlockType.MOSSY_BRICKS).get().defaultBlockState();
                int side = Math.abs(across);
                boolean lavaChannel = side == 5 && depth >= 11 && depth <= 13;

                for (int height = -1; height >= -4; height--) {
                    BlockPos support = at(across, height, depth);
                    if (!clip.isInside(support)) break;
                    if (!(lavaChannel && height == -1) && level.getBlockState(support).isSolidRender(level, support)) break;
                    level.setBlock(support, brick, 2);
                }
                for (int height = 0; height <= 9; height++) {
                    BlockState state = Blocks.AIR.defaultBlockState();
                    if (height == 0) state = side <= 1 || depth == 4 || depth == 13 ? smooth : brick;

                    boolean rearWall = depth == DEPTH;
                    boolean sideWall = side == HALF_WIDTH && depth >= 3;
                    boolean sideDoor = depth >= 7 && depth <= 9 && height <= 3;
                    if (height >= 1 && height <= 5 && (rearWall || (sideWall && !sideDoor))) {
                        boolean slot = height >= 3 && height <= 4 && (rearWall ? side == 3 : depth % 4 == 2);
                        if (!slot) state = height == 1 && (across + depth) % 4 == 0 ? moss : brick;
                    }

                    boolean column = (side == 6 && (depth == 4 || depth == 9 || depth == 14))
                        || (depth == 2 && side == 3);
                    if (column && height >= 1 && height <= 5) state = height == 1 || height == 5 ? carved : smooth;
                    if (depth == 2 && ((height == 4 && side == 2) || (height == 5 && side <= 3))) state = carved;
                    if (height == 6 && depth >= 3 && (side >= 6 || depth >= 14)) state = brick;
                    if (height == 7 && depth >= 3 && (side == 7 || (depth == 16 && side >= 3))) {
                        state = rock.getStair(BlockType.BRICKS).get().defaultBlockState().setValue(StairBlock.FACING,
                            depth == 16 ? inward.getOpposite() : across > 0 ? inward.getCounterClockWise() : inward.getClockWise());
                    }
                    if (height == 5 && ((side == 7 && (depth == 6 || depth == 11)) || (side == 2 && depth == 15))) {
                        state = CityRockProcessor.lampState(across == 2 ? Metal.BLUE_STEEL : Metal.BISMUTH_BRONZE, true);
                    }

                    if (side <= 2 && depth >= 8 && depth <= 12 && height == 1) state = smooth;
                    if (side <= 1 && depth >= 9 && depth <= 11 && height == 2) state = carved;
                    if (across == 0 && depth == 10 && height == 2) {
                        state = TFCBlocks.CHARCOAL_PILE.get().defaultBlockState().setValue(CharcoalPileBlock.LAYERS, 5);
                    }
                    if (lavaChannel && height == 0) state = Blocks.LAVA.defaultBlockState();
                    boolean channelRim = ((side == 4 || side == 6) && depth >= 11 && depth <= 13)
                        || (side == 5 && (depth == 10 || depth == 14));
                    if (channelRim && height == 1) state = brick;
                    if (height == 1 && depth == 15 && side == 4
                        && level.getBlockState(at(across, height, depth)).is(Wood.KAPOK.getBlock(Wood.BlockType.CHEST).get())) continue;
                    BlockPos target = at(across, height, depth);
                    if (clip.isInside(target)) level.setBlock(target, state, 2);
                }
            }
        }
        fuelLavaLamp(level, clip);
        placeKapokChest(level, clip, random, at(-4, 1, 15), MAIN_LOOT);
        placeKapokChest(level, clip, random, at(4, 1, 15), SUPPLIES);
    }

    private void fuelLavaLamp(WorldGenLevel level, BoundingBox clip) {
        BlockPos pos = at(2, 5, 15);
        if (!clip.isInside(pos) || !(level.getBlockEntity(pos) instanceof LampBlockEntity lamp)) return;
        int capacity = TFCConfig.SERVER.lampCapacity.get();
        if (capacity > 0) {
            var initialTank = new FluidTank(capacity);
            initialTank.setFluid(new FluidStack(Fluids.LAVA, capacity));
            var data = new CompoundTag();
            data.put("tank", initialTank.writeToNBT(level.registryAccess(), new CompoundTag()));
            data.putLong("tick", Calendars.SERVER.getTicks());
            lamp.loadAdditional(data, level.registryAccess());
            if (lamp.getFuel() != null) {
                level.setBlock(pos, level.getBlockState(pos).setValue(LampBlock.LIT, true), 2);
            }
        }
    }

    private void placeKapokChest(WorldGenLevel level, BoundingBox clip, RandomSource random, BlockPos pos, ResourceKey<LootTable> table) {
        var kapokChest = Wood.KAPOK.getBlock(Wood.BlockType.CHEST).get();
        if (clip.isInside(pos) && !level.getBlockState(pos).is(kapokChest)) {
            createChest(level, clip, random, pos, table, kapokChest.defaultBlockState().setValue(ChestBlock.FACING, inward.getOpposite()));
        }
    }

    private BlockPos at(int across, int height, int depth) {
        return project(entrance, inward, across, height, depth);
    }

    private static BlockPos project(BlockPos origin, Direction direction, int across, int height, int depth) {
        return origin.relative(direction, depth).relative(direction.getClockWise(), across).above(height);
    }

    private static ResourceKey<LootTable> loot(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, path));
    }
}
