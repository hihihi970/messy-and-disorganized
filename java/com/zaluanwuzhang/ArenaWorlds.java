package com.zaluanwuzhang;

import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * 基岩房对抗（Arena）世界玩法工具。
 *
 * 判定：世界维度类型 == zaluanwuzhang:arena（自定义 dimension_type，由世界预设引用）。
 * 初始化（首个玩家进入时）：以出生点为中心铺一座 15x15x8 的基岩房，冻结世界时间（静止）。
 * 玩家开局：自动切成创造模式、清空背包、发放 静止表钟 + 仇恨棒 + 清场物品。
 * 开战：右键静止表钟解除冻结并点亮红蓝血量 HUD（ARENA_BATTLE=true）。
 */
public final class ArenaWorlds {
	/** 竞技场维度的维度类型 key（数据文件 data/zaluanwuzhang/dimension_type/arena.json）。 */
	public static final ResourceKey<DimensionType> ARENA_DIMENSION_TYPE =
		ResourceKey.create(Registries.DIMENSION_TYPE, Identifier.fromNamespaceAndPath(ZaluanwuzhangMod.MOD_ID, "arena"));

	/** 房间半宽（含墙），15x15。 */
	private static final int HALF = 7;
	/** 房间净高（墙的方块数），内部 6 格高。 */
	private static final int HEIGHT = 7;
	/** 地板 Y 坐标（超平坦地面 -61，地板再下沉一层）。 */
	private static final int FLOOR_Y = -62;

	private ArenaWorlds() {
	}

	/** 当前 Level 是否为基岩房对抗世界。 */
	public static boolean isArena(Level level) {
		if (level == null) {
			return false;
		}
		return level.dimensionTypeRegistration().unwrapKey()
			.map(k -> k.equals(ARENA_DIMENSION_TYPE))
			.orElse(false);
	}

	/** 竞技场维度首次进入时：铺基岩房 + 冻结世界（静止）。只执行一次。 */
	public static void initArena(ServerLevel level) {
		Boolean init = ((AttachmentTarget) level).getAttached(ZaluanwuzhangMod.ARENA_INIT);
		if (init != null && init) {
			return;
		}
		((AttachmentTarget) level).setAttached(ZaluanwuzhangMod.ARENA_INIT, true);

		// 基岩房以本维度实际出生点（respawn data）为中心：超平坦新世界出生点不一定在 (0,0)，
		// 之前按 (0,0) 建房导致玩家出生在房外；出生点无效时回退原点 (0,0)
		BlockPos center = roomCenter(level);
		int centerX = center.getX();
		int centerZ = center.getZ();

		int floorY = FLOOR_Y; // 超平坦地面为 -61，地板再下沉一层
		int topY = floorY + HEIGHT + 1;

		// 底部基岩
		for (int x = -HALF; x <= HALF; x++) {
			for (int z = -HALF; z <= HALF; z++) {
				level.setBlock(new BlockPos(centerX + x, floorY, centerZ + z), Blocks.BEDROCK.defaultBlockState(), 3);
			}
		}
		// 四面墙 + 顶部基岩（内部镂空）
		for (int y = floorY + 1; y <= topY; y++) {
			for (int x = -HALF; x <= HALF; x++) {
				for (int z = -HALF; z <= HALF; z++) {
					boolean wall = (x == -HALF || x == HALF || z == -HALF || z == HALF);
					if (wall || y == topY) {
						level.setBlock(new BlockPos(centerX + x, y, centerZ + z), Blocks.BEDROCK.defaultBlockState(), 3);
					}
				}
			}
		}

		// 冻结世界时间（静止；玩家不受 TickRateManager 冻结影响）
		level.tickRateManager().setFrozen(true);
		level.getServer().getPlayerList().broadcastSystemMessage(
			Component.literal("【基岩房对抗】世界已就绪：初始静止，右键静止表钟开战！"), false);
	}

	/** 玩家首次进入竞技场：创造模式 + 清空背包 + 发放开局装备 + 传送到房间内。 */
	public static void initArenaPlayer(ServerPlayer player) {
		Boolean gave = ((AttachmentTarget) player).getAttached(ZaluanwuzhangMod.ARENA_GEAR);
		if (gave != null && gave) {
			return;
		}
		((AttachmentTarget) player).setAttached(ZaluanwuzhangMod.ARENA_GEAR, true);

		player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
		player.getInventory().clearContent();

		giveItem(player, ZaluanwuzhangMod.PAUSE_CLOCK);
		giveItem(player, ZaluanwuzhangMod.HATE_STICK);
		giveItem(player, ZaluanwuzhangMod.CLEAR_STAFF);

		// 传送到基岩房内中心（出生点若在房外也能直接进房）
		if (player.level() instanceof ServerLevel sl) {
			BlockPos c = roomCenter(sl);
			// 房间内部地板 y=-61，站到内部中心 (y=-60)，头顶还有 4 格空间（内部 6 格高）
			player.teleportTo(c.getX() + 0.5D, -60.0D, c.getZ() + 0.5D);
		}

		player.sendSystemMessage(Component.literal("【基岩房对抗】创造模式已开启，可以从创造背包拿物品。"));
		player.sendSystemMessage(Component.literal("按 N 切红/蓝阵营，右键仇恨棒标记生物；手持物品/盔甲右键生物可给它穿上装备；右键静止表钟开战；右键清场物品清场并清空房内方块。"));
	}

	/** 房间中心（x/z 平面）：本维度出生点，无效时回退 (0,0)。 */
	private static BlockPos roomCenter(ServerLevel level) {
		try {
			net.minecraft.world.level.storage.LevelData.RespawnData rd = level.getRespawnData();
			if (rd != null && rd.pos() != null) {
				return rd.pos();
			}
		} catch (Throwable ignored) {
			// 出生点读取失败时按原点
		}
		return new BlockPos(0, 0, 0);
	}

	/** 清空基岩房内部区域的所有方块（保留基岩墙/顶/地板），返回清除的方块数。供清场物品使用。 */
	public static int clearArenaInterior(ServerLevel level) {
		if (!isArena(level)) {
			return 0;
		}
		BlockPos c = roomCenter(level);
		int count = 0;
		// 内部：x/z 半宽 HALF-1（6），y 从地板上一格到顶下一格（-61 … -55）
		for (int x = -HALF + 1; x <= HALF - 1; x++) {
			for (int z = -HALF + 1; z <= HALF - 1; z++) {
				for (int y = FLOOR_Y + 1; y <= FLOOR_Y + HEIGHT - 1; y++) {
					level.setBlock(new BlockPos(c.getX() + x, y, c.getZ() + z), Blocks.AIR.defaultBlockState(), 3);
					count++;
				}
			}
		}
		return count;
	}

	private static void giveItem(ServerPlayer player, net.minecraft.world.item.Item item) {
		ItemStack stack = new ItemStack(item);
		if (!player.getInventory().add(stack)) {
			player.spawnAtLocation((ServerLevel) player.level(), stack, 0.0F);
		}
	}
}
