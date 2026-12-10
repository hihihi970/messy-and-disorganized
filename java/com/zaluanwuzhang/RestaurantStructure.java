package com.zaluanwuzhang;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * 废弃的餐厅：主世界地表生成的一座 15×11 的破旧餐厅，里面住着厨师苦力怕。
 * <p>群系范围由 {@code tags/worldgen/biome/has_structure/restaurant.json} 决定（当前指向全部主世界群系）。</p>
 */
public class RestaurantStructure extends Structure {

	public static final MapCodec<RestaurantStructure> CODEC = simpleCodec(RestaurantStructure::new);

	public RestaurantStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	public StructureType<?> type() {
		return ZaluanwuzhangMod.RESTAURANT_TYPE;
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		int cx = context.chunkPos().getMiddleBlockX();
		int cz = context.chunkPos().getMiddleBlockZ();
		int minY = context.heightAccessor().getMinY();
		int y = minY;
		int lowest = Integer.MAX_VALUE;
		for (int dx = -RestaurantPiece.HALF_X; dx <= RestaurantPiece.HALF_X; dx++) {
			for (int dz = -RestaurantPiece.HALF_Z; dz <= RestaurantPiece.HALF_Z; dz++) {
				int surface = context.chunkGenerator().getBaseHeight(cx + dx, cz + dz,
					net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG,
					context.heightAccessor(), context.randomState());
				int floor = context.chunkGenerator().getBaseHeight(cx + dx, cz + dz,
					net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,
					context.heightAccessor(), context.randomState());
				// 水面比地面高说明这块是水（湖/海/河），别把餐厅建在水上
				if (surface > floor) {
					return Optional.empty();
				}
				y = Math.max(y, surface);
				lowest = Math.min(lowest, surface);
			}
		}
		if (y <= minY) {
			return Optional.empty();
		}
		// 坡太陡的地方不建，免得挖出一圈坑
		if (y - lowest > 6) {
			return Optional.empty();
		}
		final int baseY = y;
		BlockPos center = new BlockPos(cx, baseY, cz);
		return Optional.of(new GenerationStub(center, builder ->
			builder.addPiece(new RestaurantPiece(cx, baseY, cz))));
	}
}
