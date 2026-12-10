package com.zaluanwuzhang;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * 拳击手擂台本体：13×13 的石台 + 四角灯柱 + 一圈铁栏杆围绳，正中间放一个擂台箱。
 */
public class BoxerRingPiece extends StructurePiece {

	/** 半径，13×13 的台面。 */
	public static final int HALF = 6;
	/** 四角柱所在的半径。 */
	private static final int POST = 5;

	/** 沿 x 方向延伸的栏杆（东西两端相连）。 */
	private static final BlockState BAR_X = Blocks.IRON_BARS.defaultBlockState()
		.setValue(net.minecraft.world.level.block.IronBarsBlock.EAST, Boolean.TRUE)
		.setValue(net.minecraft.world.level.block.IronBarsBlock.WEST, Boolean.TRUE);
	/** 沿 z 方向延伸的栏杆（南北两端相连）。 */
	private static final BlockState BAR_Z = Blocks.IRON_BARS.defaultBlockState()
		.setValue(net.minecraft.world.level.block.IronBarsBlock.NORTH, Boolean.TRUE)
		.setValue(net.minecraft.world.level.block.IronBarsBlock.SOUTH, Boolean.TRUE);

	public BoxerRingPiece(StructurePieceSerializationContext context, CompoundTag tag) {
		super(ZaluanwuzhangMod.BOXER_RING_PIECE, tag);
	}

	public BoxerRingPiece(int centerX, int baseY, int centerZ) {
		super(ZaluanwuzhangMod.BOXER_RING_PIECE, 0,
			new BoundingBox(centerX - HALF, baseY - 1, centerZ - HALF, centerX + HALF, baseY + 5, centerZ + HALF));
	}

	private int centerX() {
		return this.boundingBox.minX() + HALF;
	}

	private int baseY() {
		return this.boundingBox.minY() + 1;
	}

	private int centerZ() {
		return this.boundingBox.minZ() + HALF;
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		// 坐标全部能从 inside bounding box 推出来，无需额外字段
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
			RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pos) {
		int cx = centerX();
		int by = baseY();
		int cz = centerZ();
		if (Boolean.getBoolean("zlw.diag.ring")) {
			System.out.println("[ZLW-DIAG-RING] postProcess center=" + cx + "," + by + "," + cz
				+ " chunk=" + chunkPos.x() + "," + chunkPos.z() + " clip=" + box);
		}

		// 1. 先把台面上方的杂方块（树叶、草、雪等）清干净，免得擂台长在树里
		for (int dx = -HALF; dx <= HALF; dx++) {
			for (int dz = -HALF; dz <= HALF; dz++) {
				for (int dy = 1; dy <= 5; dy++) {
					put(box, level, cx + dx, by + dy, cz + dz, Blocks.AIR.defaultBlockState());
				}
			}
		}

		// 2. 台面与地基
		for (int dx = -HALF; dx <= HALF; dx++) {
			for (int dz = -HALF; dz <= HALF; dz++) {
				boolean edge = Math.abs(dx) == HALF || Math.abs(dz) == HALF;
				put(box, level, cx + dx, by, cz + dz,
					(edge ? Blocks.STONE_BRICKS : Blocks.SMOOTH_STONE).defaultBlockState());
				put(box, level, cx + dx, by - 1, cz + dz, Blocks.STONE.defaultBlockState());
			}
		}

		// 3. 中央红毯（26.3 的颜色方块是 ColorCollection，用 Blocks.CARPET.red() 取红色地毯）
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				put(box, level, cx + dx, by + 1, cz + dz, Blocks.CARPET.red().defaultBlockState());
			}
		}

		// 4. 四角灯柱（3 格柱 + 海晶灯）
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) {
				int px = cx + sx * POST;
				int pz = cz + sz * POST;
				for (int dy = 1; dy <= 3; dy++) {
					put(box, level, px, by + dy, pz, Blocks.POLISHED_ANDESITE.defaultBlockState());
				}
				put(box, level, px, by + 4, pz, Blocks.SEA_LANTERN.defaultBlockState());
			}
		}

		// 5. 一圈围绳（铁栏杆，手动接好横向连接属性，否则每根都是孤立小柱子）
		for (int d = -POST; d <= POST; d++) {
			if (d != -POST && d != POST) {
				// 正面（+z 方向）中央 3 格留出入口，不然玩家得翻 1 格高的围绳才进得来
				if (Math.abs(d) > 1) {
					put(box, level, cx + d, by + 3, cz + POST, BAR_X);
				}
				put(box, level, cx + d, by + 3, cz - POST, BAR_X);
				put(box, level, cx + POST, by + 3, cz + d, BAR_Z);
				put(box, level, cx - POST, by + 3, cz + d, BAR_Z);
			}
		}

		// 6. 正中央的擂台箱
		put(box, level, cx, by + 1, cz, ZaluanwuzhangMod.BOXER_RING_CHEST.defaultBlockState());
	}

	private void put(BoundingBox clip, WorldGenLevel level, int x, int y, int z, BlockState state) {
		BlockPos p = new BlockPos(x, y, z);
		// 必须用当前区块的裁剪框：用 piece 自己的 bounding box 会写到相邻区块里，被区块边界拒绝
		if (clip.isInside(p) && this.boundingBox.isInside(p)) {
			level.setBlock(p, state, 2);
		}
	}
}
