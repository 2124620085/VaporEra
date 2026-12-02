package com.vaporeora.vaporeoramod.worldgen;

import java.util.HashMap;
import java.util.Map;
import com.mojang.serialization.MapCodec;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.blocks.rock.Rock;
import net.dries007.tfc.common.blocks.rock.Rock.BlockType;
import net.dries007.tfc.util.Metal;
import net.dries007.tfc.common.blocks.wood.Wood;
import net.dries007.tfc.world.chunkdata.ChunkData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CityRockProcessor extends StructureProcessor {
    public static final DeferredRegister<StructureProcessorType<?>> TYPES =
        DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, vaporeora.MODID);
    private static final MapCodec<CityRockProcessor> CODEC = MapCodec.unit(CityRockProcessor::new);
    private static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<CityRockProcessor>> TYPE =
        TYPES.register("rock_adaptation", () -> () -> CODEC);

    private static final class RockLookup {
        private static final Map<Block, Rock> BY_RAW = new HashMap<>();

        static {
            for (Rock rock : Rock.values()) {
                BY_RAW.put(rock.getBlock(BlockType.RAW).get(), rock);
            }
        }
    }

    @Override
    public StructureBlockInfo processBlock(LevelReader level, BlockPos origin, BlockPos pivot,
        StructureBlockInfo original, StructureBlockInfo current, StructurePlaceSettings settings) {
        BlockState source = current.state();
        var nbt = current.nbt();
        var id = BuiltInRegistries.BLOCK.getKey(source.getBlock());
        if (!id.getNamespace().equals("minecraft")) return current;
        BlockPos pos = current.pos();
        var bounds = settings.getBoundingBox();
        if (bounds != null && !bounds.isInside(pos)) return current;
        if (source.getBlock() instanceof LanternBlock) {
            return new StructureBlockInfo(pos, lampState(Metal.BISMUTH_BRONZE, source.getValue(LanternBlock.HANGING)), null);
        }
        if (nbt != null && (id.getPath().equals("chest") || id.getPath().equals("trapped_chest"))) {
            String lootTable = nbt.getString("LootTable");
            if (lootTable.equals("minecraft:chests/ancient_city") || lootTable.equals("minecraft:chests/ancient_city_ice_box")) {
                var updated = nbt.copy();
                updated.putString("LootTable", vaporeora.MODID + ":chests/wootz_ancient_city");
                updated.putString("id", "tfc:chest");
                return new StructureBlockInfo(pos, withSharedProperties(source, Wood.KAPOK.getBlock(Wood.BlockType.CHEST).get()), updated);
            }
        }
        if (source.getBlock() instanceof CandleBlock) {
            String name = id.getPath();
            DyeColor color = name.endsWith("_candle")
                ? DyeColor.byName(name.substring(0, name.length() - "_candle".length()), null)
                : null;
            Block candle = color == null ? TFCBlocks.CANDLE.get() : TFCBlocks.DYED_CANDLE.get(color).get();
            return new StructureBlockInfo(pos, withSharedProperties(source, candle).setValue(CandleBlock.LIT, false), null);
        }
        BlockType material = switch (id.getPath()) {
            case "sculk", "sculk_vein", "sculk_catalyst", "sculk_sensor", "calibrated_sculk_sensor", "sculk_shrieker" -> BlockType.BRICKS;
            case "deepslate" -> BlockType.RAW;
            case "chiseled_deepslate" -> BlockType.CHISELED;
            case "cracked_deepslate_bricks", "cracked_deepslate_tiles" -> BlockType.CRACKED_BRICKS;
            case "deepslate_bricks", "deepslate_tiles", "deepslate_brick_stairs", "deepslate_tile_stairs",
                 "deepslate_brick_slab", "deepslate_tile_slab", "deepslate_brick_wall", "deepslate_tile_wall" -> BlockType.BRICKS;
            case "polished_deepslate", "polished_deepslate_stairs", "polished_deepslate_slab", "polished_deepslate_wall" -> BlockType.SMOOTH;
            case "cobbled_deepslate", "cobbled_deepslate_stairs", "cobbled_deepslate_slab", "cobbled_deepslate_wall" -> BlockType.COBBLE;
            default -> source.is(BlockTags.WOOL) ? BlockType.SMOOTH : null;
        };
        if (material == null) return current;
        Rock rock = surfaceRock(level, pos);
        BlockType finalMaterial = material == BlockType.BRICKS && isMossAccent(pos)
            ? BlockType.MOSSY_BRICKS : material;
        Block replacement = switch (source.getBlock()) {
            case StairBlock stairs -> rock.getStair(finalMaterial).get();
            case SlabBlock slab -> rock.getSlab(finalMaterial).get();
            case WallBlock wall -> rock.getWall(finalMaterial).get();
            default -> rock.getBlock(finalMaterial).get();
        };
        return new StructureBlockInfo(pos, withSharedProperties(source, replacement), null);
    }

    private static BlockState withSharedProperties(BlockState source, Block replacement) {
        BlockState target = replacement.defaultBlockState();
        for (Property<?> property : source.getProperties()) {
            target = copyProperty(source, target, property);
        }
        return target;
    }

    static BlockState lampState(Metal metal, boolean hanging) {
        return TFCBlocks.METALS.get(metal).get(Metal.BlockType.LAMP).get().defaultBlockState()
            .setValue(net.dries007.tfc.common.blocks.devices.LampBlock.HANGING, hanging);
    }

    static Rock surfaceRock(LevelReader level, BlockPos pos) {
        var chunk = level.getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.EMPTY, false);
        if (chunk != null) {
            var data = ChunkData.get(chunk);
            if (data.status() == ChunkData.Status.PARTIAL || data.status() == ChunkData.Status.FULL) {
                return RockLookup.BY_RAW.getOrDefault(data.getRockData().getSurfaceRock(pos.getX(), pos.getZ()).raw(), Rock.GRANITE);
            }
        }
        return Rock.GRANITE;
    }

    private static boolean isMossAccent(BlockPos pos) {
        long hash = pos.asLong() * 0x9E3779B97F4A7C15L;
        hash ^= hash >>> 29;
        return (hash & 31) == 0;
    }

    private static <T extends Comparable<T>> BlockState copyProperty(BlockState source, BlockState target, Property<T> property) {
        return target.hasProperty(property) ? target.setValue(property, source.getValue(property)) : target;
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return TYPE.get();
    }
}
