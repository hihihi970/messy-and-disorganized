package com.zaluanwuzhang;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 锯子：右手（右键）能"锯"方块拿材料，左手（攻击）能把血少的敌人血量砍半。
 *
 * <pre>
 * 原木（任意种类）   → 4 个对应木板
 * 木板（任意种类）   → 2 个木棍
 * 木台阶（任意种类） → 1 个木棍
 * 箱子               → 9 个木板
 * 火把               → 1 个木棍 + 1 个煤炭
 * </pre>
 *
 * 方块本身会被锯掉（销毁），锯出来的材料以掉落物形式掉在原地，需要自己走过去捡（每次消耗 1 点耐久）。
 */
public class SawItem extends Item {
	public SawItem(Item.Properties properties) {
		super(properties);
	}

	/** 右键方块：锯掉这个方块，然后把材料作为掉落物掉在原地。 */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		BlockState state = level.getBlockState(pos);
		List<ItemStack> drops = dropsFor(state);
		if (drops.isEmpty()) {
			return InteractionResult.PASS;
		}
		Player player = context.getPlayer();
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (Boolean.getBoolean("zlw.diag.saw")) {
			System.out.println("[ZLW-DIAG-SAW] cut block=" + state.getBlock() + " at=" + pos + " drops=" + drops);
		}
		// 箱子里原本装着的东西先照常掉出来，别让玩家锯一下就丢了整箱物资
		if ((state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST))
			&& level.getBlockEntity(pos) instanceof net.minecraft.world.Container container) {
			net.minecraft.world.Containers.dropContents(level, pos, container);
		}
		// 方块本身销毁（不掉原版掉落物），再按锯子规则掉材料
		level.removeBlock(pos, false);
		for (ItemStack stack : drops) {
			Block.popResource(level, pos, stack);
		}
		if (player != null && !player.getAbilities().instabuild) {
			context.getItemInHand().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
		}
		level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.PLAYERS, 1.0F, 1.2F);
		return InteractionResult.SUCCESS;
	}

	/** 这个方块能被锯出什么（空列表 = 锯不动）。 */
	public static List<ItemStack> dropsFor(BlockState state) {
		// 原木：先判断，因为 bamboo_block 也在 #logs 里，所以 bamboo 要在最前面拦一下
		if (state.is(BlockTags.BAMBOO_BLOCKS)) {
			return List.of(new ItemStack(Items.BAMBOO_PLANKS, 4));
		}
		if (state.is(BlockTags.LOGS)) {
			return List.of(new ItemStack(planksFor(state), 4));
		}
		if (state.is(BlockTags.PLANKS)) {
			return List.of(new ItemStack(Items.STICK, 2));
		}
		if (state.is(BlockTags.WOODEN_SLABS)) {
			return List.of(new ItemStack(Items.STICK, 1));
		}
		if (state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST)) {
			return List.of(new ItemStack(Items.OAK_PLANKS, 9));
		}
		if (state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH)) {
			return List.of(new ItemStack(Items.STICK, 1), new ItemStack(Items.COAL, 1));
		}
		return List.of();
	}

	/** 原木 → 同种木板：按方块 id 推木板 id（26.3 没有按木材种类分的原木 tag）。 */
	private static Item planksFor(BlockState state) {
		String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
		String base = path.startsWith("stripped_") ? path.substring("stripped_".length()) : path;
		String planksPath;
		if (base.endsWith("_log")) {
			planksPath = base.substring(0, base.length() - "_log".length()) + "_planks";
		} else if (base.endsWith("_wood")) {
			planksPath = base.substring(0, base.length() - "_wood".length()) + "_planks";
		} else if (base.endsWith("_stem")) {
			planksPath = base.substring(0, base.length() - "_stem".length()) + "_planks";
		} else if (base.endsWith("_hyphae")) {
			planksPath = base.substring(0, base.length() - "_hyphae".length()) + "_planks";
		} else if (base.equals("bamboo_block")) {
			planksPath = "bamboo_planks";
		} else {
			planksPath = "oak_planks";
		}
		Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
			net.minecraft.resources.Identifier.withDefaultNamespace(planksPath));
		return item == null || item == Items.AIR ? Items.OAK_PLANKS : item;
	}
}
