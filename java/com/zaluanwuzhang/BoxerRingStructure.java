package com.zaluanwuzhang;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * 拳击手擂台结构：在主世界任意生物群系的地表生成一座 13×13 擂台。
 * <p>群系范围由 {@code data/zaluanwuzhang/tags/worldgen/biome/has_structure/boxer_ring.json} 决定（当前指向全部主世界群系）。</p>
 */
public class BoxerRingStructure extends Structure {

	public static final MapCodec<BoxerRingStructure> CODEC = simpleCodec(BoxerRingStructure::new);

	public BoxerRingStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	public StructureType<?> type() {
		return ZaluanwuzhangMod.BOXER_RING_TYPE;
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		int cx = context.chunkPos().getMiddleBlockX();
		int cz = context.chunkPos().getMiddleBlockZ();
		int minY = context.heightAccessor().getMinY();
		// 取 13×13 范围内的最高地表当台面高度：太低了会被山坡埋掉，
		// 并且地形适配（beard_thin）会在四周堆出一圈石头把擂台包成井。
		int y = minY;
		for (int dx = -BoxerRingPiece.HALF; dx <= BoxerRingPiece.HALF; dx++) {
			for (int dz = -BoxerRingPiece.HALF; dz <= BoxerRingPiece.HALF; dz++) {
				y = Math.max(y, context.chunkGenerator().getBaseHeight(cx + dx, cz + dz,
					net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG,
					context.heightAccessor(), context.randomState()));
			}
		}
		if (y <= minY) {
			return Optional.empty();
		}
		final int baseY = y;
		BlockPos center = new BlockPos(cx, baseY, cz);
		if (Boolean.getBoolean("zlw.diag.ring")) {
			System.out.println("[ZLW-DIAG-RING] findGenerationPoint cx=" + cx + " y=" + baseY + " cz=" + cz);
		}
		return Optional.of(new GenerationStub(center, builder ->
			builder.addPiece(new BoxerRingPiece(cx, baseY, cz))));
	}
}
