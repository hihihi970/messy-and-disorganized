package com.zaluanwuzhang;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * 小刀。
 *  - 左键：普通近战（27.3 sword 属性，见注册处）。
 *  - 右键生物：把生物"插"进刀里（刀里只能装一只；已有生物时再右键生物只提示、不生效）。
 *  - 插着生物时右键方块：把生物放到点击面旁边的位置，刀留在手里变回空刀。
 *  - 插着生物时右键空气：把生物沿视线甩出去，刀留在手里变回空刀。
 * 刀里存的是这只生物自己的完整数据，放出来 / 甩出去的都是原来那只（血量、装备、名字都不变）。
 */
public class KnifeItem extends Item {
	public KnifeItem(Item.Properties properties) {
		super(properties);
	}

	@Override
	public Component getName(ItemStack stack) {
		EntityType<?> captured = KnifeData.getCaptured(stack);
		if (captured == null) {
			return Component.translatable("item.zaluanwuzhang.knife");
		}
		return Component.translatable("item.zaluanwuzhang.knife_with", captured.getDescription());
	}

	/** 右键生物 → 插进去。 */
	@Override
	public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
		if (target instanceof Player) {
			return InteractionResult.PASS;
		}
		if (player.level().isClientSide()) {
			// 客户端也写一份，创造模式下客户端槽位同步才不会把服务端写入覆盖回去
			ItemStack predicted = stack.copy();
			KnifeData.setCaptured(predicted, target.getType());
			player.setItemInHand(hand, predicted);
			return InteractionResult.SUCCESS;
		}
		if (KnifeData.isCaptured(stack)) {
			player.sendOverlayMessage(Component.literal("刀里已经插着一只生物了：右键地面放出来，右键空气扔出去"));
			return InteractionResult.FAIL;
		}
		ItemStack written = stack.copy();
		KnifeData.setCaptured(written, target); // 连这只生物自己的数据一起存，放出来还是它
		player.setItemInHand(hand, written); // 26.3 手持物品是副本，必须换实例写回
		player.getInventory().setChanged();
		if (player.containerMenu != null) {
			player.containerMenu.broadcastChanges(); // 立刻同步客户端，防止被旧状态覆盖
		}
		target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
			SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0F, 0.5F);
		target.discard();
		if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
			ZaluanwuzhangMod.KNIFE_CAPTURE.fire(sp);
		}
		return InteractionResult.SUCCESS;
	}

	/** 插着生物时右键方块 → 放生（放出来的还是原来那只）。 */
	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Player player = ctx.getPlayer();
		ItemStack stack = player != null ? player.getItemInHand(ctx.getHand()) : ctx.getItemInHand();
		CompoundTag captured = KnifeData.getCapturedNbt(stack);
		if (captured == null) {
			return InteractionResult.PASS;
		}
		Level level = ctx.getLevel();
		if (!(level instanceof ServerLevel serverLevel)) {
			return InteractionResult.SUCCESS;
		}
		BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
		Vec3 spawnPos = Vec3.atBottomCenterOf(pos);
		if (spawnCaptured(serverLevel, captured, spawnPos) == null) {
			if (player != null) {
				player.sendOverlayMessage(Component.literal("这里放不下它"));
			}
			return InteractionResult.FAIL;
		}
		KnifeData.clear(stack);
		if (player != null) {
			player.setItemInHand(ctx.getHand(), stack); // 26.3 手持物品是副本，必须写回
		}
		serverLevel.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z,
			SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.5F);
		return InteractionResult.SUCCESS;
	}

	/** 插着生物时右键空气 → 把生物甩出去（刀留在手里，变回空刀；甩出去的是原来那只）。 */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		CompoundTag captured = KnifeData.getCapturedNbt(stack);
		if (captured == null) {
			return InteractionResult.PASS;
		}
		if (!(level instanceof ServerLevel serverLevel)) {
			return InteractionResult.SUCCESS;
		}
		Vec3 dir = player.getLookAngle();
		Vec3 spawnPos = player.getEyePosition().add(dir.scale(0.6));
		Entity entity = spawnCaptured(serverLevel, captured, spawnPos);
		if (entity == null) {
			player.sendOverlayMessage(Component.literal("这里甩不出它"));
			return InteractionResult.FAIL;
		}
		// 沿视线甩出：生物带初速度飞出，之后交给原版物理（重力、落地、AI 都正常）
		entity.setDeltaMovement(dir.x * 1.4, dir.y * 1.4 + 0.15, dir.z * 1.4);
		entity.syncVelocity = true;
		serverLevel.playSound(null, player, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F, 1.3F);
		KnifeData.clear(stack);
		player.setItemInHand(hand, stack); // 26.3 手持物品是副本，必须写回
		return InteractionResult.SUCCESS;
	}

	/** 按刀里存的完整数据，把原来那只生物还原到指定位置；失败返回 null。 */
	public static Entity spawnCaptured(ServerLevel level, CompoundTag nbt, Vec3 pos) {
		String id = nbt.getString("id").orElse("");
		if (id.isEmpty()) {
			return null;
		}
		EntityType<?> type;
		try {
			type = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(id)).orElse(null);
		} catch (Exception e) {
			return null;
		}
		if (type == null) {
			return null;
		}
		Entity entity = type.create(level, EntitySpawnReason.MOB_SUMMONED);
		if (entity == null) {
			return null;
		}
		try {
			entity.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), nbt));
		} catch (Exception e) {
			return null;
		}
		// 换个新 UUID：原个体已被移除，避免撞车导致加不进世界
		entity.setUUID(UUID.randomUUID());
		entity.setPos(pos.x, pos.y, pos.z);
		entity.setDeltaMovement(Vec3.ZERO);
		if (entity instanceof Mob mob) {
			mob.setPersistenceRequired();
		}
		if (!level.addFreshEntity(entity)) {
			return null;
		}
		return entity;
	}

	/** 在指定位置新生成一只该类生物（诊断/旧调用用）。 */
	public static Entity spawnCaptured(ServerLevel level, EntityType<?> type, Vec3 pos) {
		Entity entity = type.create(level, EntitySpawnReason.MOB_SUMMONED);
		if (entity == null) {
			return null;
		}
		entity.setPos(pos.x, pos.y, pos.z);
		if (entity instanceof Mob mob) {
			mob.setPersistenceRequired();
		}
		level.addFreshEntity(entity);
		return entity;
	}
}
