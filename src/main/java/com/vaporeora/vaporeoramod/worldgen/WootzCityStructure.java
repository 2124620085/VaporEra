package com.vaporeora.vaporeoramod.worldgen;

import java.util.Optional;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.MapCodec;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class WootzCityStructure extends Structure {
    public static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, vaporeora.MODID);
    private static final MapCodec<WootzCityStructure> CODEC = JigsawStructure.CODEC.xmap(WootzCityStructure::new, city -> city.jigsaw);
    private static final DeferredHolder<StructureType<?>, StructureType<WootzCityStructure>> TYPE =
        TYPES.register("wootz_ancient_city", () -> () -> CODEC);

    private final JigsawStructure jigsaw;

    private WootzCityStructure(JigsawStructure jigsaw) {
        super(jigsaw.getModifiedStructureSettings());
        this.jigsaw = jigsaw;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return jigsaw.findGenerationPoint(context).map(stub -> {
            var builder = stub.getPiecesBuilder();
            var pieces = builder.build().pieces();
            var center = pieces.getFirst().getBoundingBox();
            int floor = center.minY();
            MetallurgyCourt best = null;
            long bestScore = Long.MAX_VALUE;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos edge = new BlockPos(
                    direction == Direction.EAST ? center.maxX() : direction == Direction.WEST ? center.minX() : center.getCenter().getX(),
                    floor,
                    direction == Direction.SOUTH ? center.maxZ() : direction == Direction.NORTH ? center.minZ() : center.getCenter().getZ());
                MetallurgyCourt court = new MetallurgyCourt(edge.relative(direction), direction);
                BlockPos middle = edge.relative(direction, 11);
                int surface = context.chunkGenerator().getFirstFreeHeight(middle.getX(), middle.getZ(),
                    Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
                long collisions = pieces.stream().filter(piece -> piece.getBoundingBox().intersects(court.getBoundingBox())).count();
                long score = 64 * collisions + Math.abs(surface - floor - 1);
                if (score < bestScore) {
                    best = court;
                    bestScore = score;
                }
            }
            builder.addPiece(best);
            return new GenerationStub(stub.position(), Either.right(builder));
        });
    }

    @Override
    public StructureType<?> type() {
        return TYPE.get();
    }
}
