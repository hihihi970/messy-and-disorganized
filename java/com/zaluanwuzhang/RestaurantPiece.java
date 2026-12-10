package com.zaluanwuzhang;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * 废弃的餐厅本体：15×11 的木地板、破破烂烂的石墙、塌了一半的屋顶、
 * 一排厨房台面、两张杂桌，柜台后面一个箱子（战利品表 chests/restaurant），
 * 以及两个「厨师苦力怕」刷怪笼。
 */
public class RestaurantPiece extends StructurePiece {

	public static final int HALF_X = 7;
	public static final int HALF_Z = 5;
	/** 墙体高度（从地板往上 1..4 格是墙）。 */
	private static final int WALL_TOP = 4;

	private static final ResourceKey<LootTable> LOOT =
		ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
			net.minecraft.resources.Identifier.fromNamespaceAndPath(ZaluanwuzhangMod.MOD_ID, "chests/restaurant"));

	public RestaurantPiece(StructurePieceSerializationContext context, CompoundTag tag) {
		super(ZaluanwuzhangMod.RESTAURANT_PIECE, tag);
	}

	public RestaurantPiece(int centerX, int baseY, int centerZ) {
		super(ZaluanwuzhangMod.RESTAURANT_PIECE, 0,
			new BoundingBox(centerX - HALF_X, baseY - 1, centerZ - HALF_Z,
				centerX + HALF_X, baseY + 16, centerZ + HALF_Z));
	}

	private int centerX() {
		return this.boundingBox.minX() + HALF_X;
	}

	private int baseY() {
		return this.boundingBox.minY() + 1;
	}

	private int centerZ() {
		return this.boundingBox.minZ() + HALF_Z;
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
			RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pos) {
		int cx = centerX();
		int by = baseY();
		int cz = centerZ();

		BlockState planks = Blocks.OAK_PLANKS.defaultBlockState();
		BlockState darkPlanks = Blocks.DARK_OAK_PLANKS.defaultBlockState();
		BlockState cobble = Blocks.COBBLESTONE.defaultBlockState();
		BlockState mossy = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
		BlockState deepslate = Blocks.DEEPSLATE_BRICKS.defaultBlockState();

		// 1. 先把整个占地范围从地板往上 14 格全部削平（连山坡、积雪一起挖掉），
		//    防止餐厅被地形埋住只露出半个屋顶
		for (int dx = -HALF_X; dx <= HALF_X; dx++) {
			for (int dz = -HALF_Z; dz <= HALF_Z; dz++) {
				for (int dy = 1; dy <= 14; dy++) {
					put(box, level, cx + dx, by + dy, cz + dz, Blocks.AIR.defaultBlockState());
				}
			}
		}

		// 2. 地板（有破洞）与地基
		for (int dx = -HALF_X; dx <= HALF_X; dx++) {
			for (int dz = -HALF_Z; dz <= HALF_Z; dz++) {
				put(box, level, cx + dx, by - 1, cz + dz, cobble);
				boolean hole = random.nextInt(100) < 12 && Math.abs(dx) < HALF_X - 1 && Math.abs(dz) < HALF_Z - 1;
				put(box, level, cx + dx, by, cz + dz, hole ? Blocks.AIR.defaultBlockState() : planks);
			}
		}

		// 3. 四面墙：石头为主，参杂苔石与整块缺口，看着像废弃的
		for (int dy = 1; dy <= WALL_TOP; dy++) {
			for (int dx = -HALF_X; dx <= HALF_X; dx++) {
				for (int dz = -HALF_Z; dz <= HALF_Z; dz++) {
					boolean edge = Math.abs(dx) == HALF_X || Math.abs(dz) == HALF_Z;
					if (!edge) {
						continue;
					}
					BlockState state;
					int roll = random.nextInt(100);
					if (roll < 18) {
						state = Blocks.AIR.defaultBlockState();
					} else if (roll < 55) {
						state = mossy;
					} else {
						state = cobble;
					}
					put(box, level, cx + dx, by + dy, cz + dz, state);
				}
			}
		}

		// 4. 四角柱子用深板岩砖，给个骨架
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) {
				for (int dy = 1; dy <= WALL_TOP; dy++) {
					put(box, level, cx + sx * HALF_X, by + dy, cz + sz * HALF_Z, deepslate);
				}
			}
		}

		// 5. 正门：+z 面中间 3 格宽 2 格高
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = 1; dy <= 2; dy++) {
				put(box, level, cx + dx, by + dy, cz + HALF_Z, Blocks.AIR.defaultBlockState());
			}
		}

		// 6. 屋顶：深色橡木，塌掉一部分
		for (int dx = -HALF_X; dx <= HALF_X; dx++) {
			for (int dz = -HALF_Z; dz <= HALF_Z; dz++) {
				boolean hole = random.nextInt(100) < 15;
				put(box, level, cx + dx, by + WALL_TOP + 1, cz + dz,
					hole ? Blocks.AIR.defaultBlockState() : darkPlanks);
			}
		}

		// 7. 厨房台面：靠 -z 一侧一排 barrels / 烟熏炉 / 合成台
		BlockState[] counter = {
			Blocks.BARREL.defaultBlockState(),
			Blocks.SMOKER.defaultBlockState(),
			Blocks.CRAFTING_TABLE.defaultBlockState(),
			Blocks.BARREL.defaultBlockState(),
			Blocks.FURNACE.defaultBlockState(),
			Blocks.BARREL.defaultBlockState()
		};
		for (int i = 0; i < counter.length; i++) {
			put(box, level, cx - 5 + i, by + 1, cz - 3, counter[i]);
			put(box, level, cx - 5 + i, by + 2, cz - 3, Blocks.AIR.defaultBlockState());
		}
		// 台面上摆几个成品菜（南瓜、甜菜根当摆盘）
		put(box, level, cx - 4, by + 2, cz - 3, Blocks.PUMPKIN.defaultBlockState());
		put(box, level, cx - 2, by + 2, cz - 3, Blocks.CAKE.defaultBlockState());

		// 8. 两张餐桌（栅栏当桌腿 + 压力板当桌面）
		for (int t = 0; t < 2; t++) {
			int tx = cx - 3 + t * 6;
			int tz = cz + 2;
			put(box, level, tx, by + 1, tz, Blocks.OAK_FENCE.defaultBlockState());
			put(box, level, tx, by + 2, tz, Blocks.OAK_PRESSURE_PLATE.defaultBlockState());
			for (int dz = -1; dz <= 1; dz += 2) {
				put(box, level, tx, by + 1, tz + dz, Blocks.OAK_STAIRS.defaultBlockState());
			}
		}

		// 9. 吊灯：屋顶下面挂几个灯笼
		put(box, level, cx - 3, by + WALL_TOP, cz + 1, Blocks.LANTERN.defaultBlockState());
		put(box, level, cx + 3, by + WALL_TOP, cz + 1, Blocks.LANTERN.defaultBlockState());

		// 10. 蜘蛛网、蘑菇，荒废感
		for (int i = 0; i < 6; i++) {
			int wx = cx + random.nextInt(HALF_X * 2 - 2) - HALF_X + 1;
			int wz = cz + random.nextInt(HALF_Z * 2 - 2) - HALF_Z + 1;
			put(box, level, wx, by + 1 + random.nextInt(3), wz, Blocks.COBWEB.defaultBlockState());
		}

		// 11. 柜台后面的箱子（战利品表 chests/restaurant）
		createChest(level, box, random, cx + 4, by + 1, cz - 3, LOOT);

		// 12. 两个厨师苦力怕刷怪笼，放在餐厅两头
		spawner(box, level, random, cx - 4, by + 1, cz + 3);
		spawner(box, level, random, cx + 4, by + 1, cz + 3);
	}

	private void spawner(BoundingBox clip, WorldGenLevel level, RandomSource random, int x, int y, int z) {
		BlockPos p = new BlockPos(x, y, z);
		if (!clip.isInside(p) || !this.boundingBox.isInside(p)) {
			return;
		}
		level.setBlock(p, Blocks.SPAWNER.defaultBlockState(), 2);
		if (level.getBlockEntity(p) instanceof SpawnerBlockEntity be) {
			be.setEntityId(ZaluanwuzhangMod.COOK_CREEPER, random);
		}
	}

	private void put(BoundingBox clip, WorldGenLevel level, int x, int y, int z, BlockState state) {
		BlockPos p = new BlockPos(x, y, z);
		if (clip.isInside(p) && this.boundingBox.isInside(p)) {
			level.setBlock(p, state, 2);
		}
	}
}
