package com.zaluanwuzhang;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.SlimeRenderer;
import net.minecraft.resources.Identifier;

/**
 * 客户端初始化：注册自定义实体渲染器 + 仇恨棒阵营切换按键（N）+ 竞技场红蓝血量 HUD。
 *  - 智慧铁傀儡：复用铁傀儡模型/纹理 + 躲闪/摔倒动画
 *  - 无名之僵：复用僵尸模型 + 自定义贴图 + 躲闪动画
 *  - 疯狂史莱姆：直接用原版史莱姆渲染器（纹理就是原版史莱姆）
 *
 * 26.3 按键体系是 SDL：InputConstants.isKeyDown(int) 直接查 SDL_GetKeyboardState，
 * 索引是 SDL scancode（原版 keyForward 注册 26 = SDL 的 W）。N 键 = InputConstants.KEY_N（17）。
 * 触发用双保险：KeyMapping.consumeClick（事件链）+ SDL 物理轮询边沿（确定性，
 * 不依赖事件回调）。聊天框打字按 N 也可能触发，但服务端只对手持仇恨棒生效。
 */
public class ZaluanwuzhangClient implements ClientModInitializer {
	/** 仇恨棒：按 N 切换红/蓝阵营（服务端校验是否手持仇恨棒并提示）。 */
	public static KeyMapping SWITCH_TEAM_KEY;
	/** SDL scancode 轮询的边沿状态（防按住连发）。 */
	private static boolean nKeyDown = false;
	/** 竞技场 HUD 状态（服务端 ArenaHudPayload 更新）。 */
	private static volatile double hudRedHp = 0.0;
	private static volatile double hudBlueHp = 0.0;
	private static volatile boolean hudBattle = false;
	/** 诊断日志：修复切换问题时用于在 latest.log 定位卡点，验证后可移除。 */
	private static final boolean DIAG = true;
	/** 临时诊断：小刀截图计数（-Dzlw.diag.knife=true 时才走）。 */
	private static int diagKnifeTicks = 0;
	/** 临时诊断：标枪截图计数（-Dzlw.diag.javshot=true 时才走）。 */
	private static int diagJavShotTicks = 0;
	/** 临时诊断：桃木剑截图计数（-Dzlw.diag.peach=true 时才走）。 */
	private static int diagPeachTicks = 0;
	/** 临时诊断：厨师苦力怕截图计数（-Dzlw.diag.cook=true 时才走）。 */
	private static int diagCookTicks = 0;
	/** 临时诊断：创造栏归属检查计数（-Dzlw.diag.tab=true 时才走）。 */
	private static int diagTabTicks = 0;
	/** 临时诊断：锯子手持截图计数（-Dzlw.diag.sawshot=true 时才走）。 */
	private static int diagSawShotTicks = 0;
	private static int diagBoxerShotTicks = 0;
	private static int diagRingShotTicks = 0;
	private static int diagBerserkShotTicks = 0;
	private static int diagSpearShotTicks = 0;
	private static boolean diagBerserkShotBoss = false;
	private static int diagBerserkShotExec = 0;
	private static boolean diagBerserkExecWas = false;
	private static boolean diagBerserkShotAfter = false;
	private static boolean diagBerserkShotDrop = false;
	private static int diagBerserkDeadTicks = 0;
	private static net.minecraft.client.CameraType diagRingOldCam = null;
	private static int diagRingOldFov = -1;
	private static net.minecraft.client.CameraType diagBoxerOldCam = null;
	private static int diagBoxerOldFov = -1;
	private static void diag(String msg) {
		if (DIAG) System.out.println("[ZLW-CLIENT] " + msg);
	}

	/** 自测用：带 UI 截图（BOSS 血条在 HUD 上，必须含 UI 才拍得到）。 */
	private static void grabBerserk(net.minecraft.client.Minecraft client, String tag) {
		try {
			net.minecraft.client.Screenshot.grab(client, true);
			diag("berserk screenshot: " + tag + " at " + diagBerserkShotTicks);
		} catch (Throwable t) {
			diag("berserk screenshot FAILED (" + tag + "): " + t);
		}
	}

	@Override
	public void onInitializeClient() {
		diag("onInitializeClient START");
		EntityRendererRegistry.register(ZaluanwuzhangMod.WISDOM_IRON_GOLEM, WisdomIronGolemRenderer::new);
		EntityRendererRegistry.register(ZaluanwuzhangMod.NAMELESS_ZOMBIE, NamelessZombieRenderer::new);
		EntityRendererRegistry.register(ZaluanwuzhangMod.CRAZY_SLIME, SlimeRenderer::new);
		// 拳击手骷髅：复用原版骷髅渲染器，只换自定义皮肤
		EntityRendererRegistry.register(ZaluanwuzhangMod.BOXER_SKELETON, BoxerSkeletonRenderer::new);
		// 狂暴铁傀儡：复用原版铁傀儡几何与原版贴图，动画自播（走动/攻击/处决）
		EntityRendererRegistry.register(ZaluanwuzhangMod.BERSERK_IRON_GOLEM, BerserkGolemRenderer::new);
		EntityRendererRegistry.register(ZaluanwuzhangMod.BOOMERANG, BoomerangEntityRenderer::new);
		// 投出的标枪：自建 3D 模型（枪尖朝飞行方向），贴图按材质切换
		EntityRendererRegistry.register(ZaluanwuzhangMod.JAVELIN, JavelinEntityRenderer::new);
		// 扔出去的封闭袋：直接用原版投掷物渲染器画袋子图标
		EntityRendererRegistry.register(ZaluanwuzhangMod.SEALED_BAG_PROJECTILE,
			context -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<BagProjectile>(context));
		EntityRendererRegistry.register(ZaluanwuzhangMod.COOK_CREEPER, CookCreeperRenderer::new);
		diag("renderers registered");
		// 启动即烘焙回旋镖 3D 模型：bake 失败会直接抛异常（启动自测能抓到），
		// parts = root + 5 个方块部件
		diag("boomerang 3d model baked, parts=" + BoomerangModel.INSTANCE.allParts().size());
		// 启动即烘焙标枪 3D 模型：bake 失败会直接抛异常（启动自测能抓到）
		diag("javelin 3d model baked, parts=" + JavelinModel.INSTANCE.allParts().size());

		// 竞技场红/蓝总血量 HUD（开战后左上红方、右上蓝方）
		ClientPlayNetworking.registerGlobalReceiver(ArenaHudPayload.TYPE, (payload, context) -> {
			context.client().execute(() -> {
				hudRedHp = payload.redHp();
				hudBlueHp = payload.blueHp();
				hudBattle = payload.battle();
				diag("arena hud updated red=" + hudRedHp + " blue=" + hudBlueHp + " battle=" + hudBattle);
			});
		});
		HudElementRegistry.addLast(
			Identifier.fromNamespaceAndPath(ZaluanwuzhangMod.MOD_ID, "arena_hud"),
			(GuiGraphicsExtractor extractor, net.minecraft.client.DeltaTracker deltaTracker) -> {
				if (!hudBattle) {
					return;
				}
				net.minecraft.client.gui.Font font = Minecraft.getInstance().font;
				String redText = "红方血量 " + (int) hudRedHp;
				String blueText = "蓝方血量 " + (int) hudBlueHp;
				extractor.text(font, redText, 8, 8, 0xFFFF5555);
				extractor.text(font, blueText, extractor.guiWidth() - font.width(blueText) - 8, 8, 0xFF55AAFF);
			});
		diag("arena hud registered");

		SWITCH_TEAM_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping(
			"key.zaluanwuzhang.switch_team",
			InputConstants.Type.KEYBOARD,
			InputConstants.KEY_N, // 26.3 = SDL scancode：KEY_N = 17（45 是减号键！）
			KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ZaluanwuzhangMod.MOD_ID, "main"))
		));
		diag("key mapping registered");
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.player == null) {
				nKeyDown = false;
				return;
			}
			// 临时诊断（-Dzlw.diag.spear=true）：背面/正面/第一人称各拍一张，核对 32×32 手持贴图
			if (Boolean.getBoolean("zlw.diag.spear") && client.level != null) {
				diagSpearShotTicks++;
				if (diagSpearShotTicks == 55) {
					try {
						client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
						diag("spear camera -> third person back");
					} catch (Throwable t) {
						diag("spear camera FAILED: " + t);
					}
				}
				if (diagSpearShotTicks == 110) {
					try {
						client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
						diag("spear camera -> third person front");
					} catch (Throwable t) {
						diag("spear camera FAILED: " + t);
					}
				}
				if (diagSpearShotTicks == 170) {
					try {
						client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
						diag("spear camera -> first person");
					} catch (Throwable t) {
						diag("spear camera FAILED: " + t);
					}
				}
				if (diagSpearShotTicks == 80 || diagSpearShotTicks == 140 || diagSpearShotTicks == 200) {
					try {
						net.minecraft.client.Screenshot.grab(client, false);
						diag("spear screenshot at tick " + diagSpearShotTicks);
					} catch (Throwable t) {
						diag("spear screenshot FAILED: " + t);
					}
				}
				// 附带：模拟"按住右键蓄力投掷"的姿势（-Dzlw.diag.pose=true），核对枪尖朝向
				if (Boolean.getBoolean("zlw.diag.pose")) {
					if (diagSpearShotTicks == 60) {
						try {
							client.player.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
							diag("pose start using=" + client.player.isUsingItem()
								+ " anim=" + client.player.getUseItem().getUseAnimation());
						} catch (Throwable t) {
							diag("pose start FAILED: " + t);
						}
					}
					// 服务端状态同步会打断本地 useItem，这里每 tick 续上，保证截图时确实处于蓄力姿势
					if (diagSpearShotTicks > 60 && diagSpearShotTicks <= 200 && !client.player.isUsingItem()
							&& client.player.getMainHandItem().getItem() == ZaluanwuzhangMod.ENDER_SODIUM_JAVELIN) {
						client.player.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
					}
					if (diagSpearShotTicks == 80 || diagSpearShotTicks == 140 || diagSpearShotTicks == 200) {
						diag("pose state using=" + client.player.isUsingItem()
							+ " remain=" + client.player.getUseItemRemainingTicks()
							+ " hand=" + client.player.getMainHandItem());
					}
					if (diagSpearShotTicks == 205) {
						client.player.stopUsingItem();
						diag("pose stop");
					}
				}
			}
			if (Boolean.getBoolean("zlw.diag.knife")) {
				diagKnifeTicks++;
				if (diagKnifeTicks >= 60 && diagKnifeTicks <= 320 && diagKnifeTicks % 40 == 20) {
					try {
						net.minecraft.client.Screenshot.grab(client, false);
						diag("knife screenshot at tick " + diagKnifeTicks);
					} catch (Throwable t) {
						diag("knife screenshot FAILED: " + t);
					}
				}
			}
			// 自测（-Dzlw.diag.cook=true）：每隔 20 tick 截图，核对餐厅结构与厨师苦力怕外观
			if (Boolean.getBoolean("zlw.diag.cook") && client.level != null) {
				diagCookTicks++;
				if (diagCookTicks >= 20 && diagCookTicks <= 200 && diagCookTicks % 20 == 0) {
					try {
						net.minecraft.client.Screenshot.grab(client, false);
						diag("cook screenshot at tick " + diagCookTicks);
					} catch (Throwable t) {
						diag("cook screenshot FAILED: " + t);
					}
				}
			}
			// 临时诊断（-Dzlw.diag.boxer=true）：镜头对准拳击手骷髅截图，核对模型与贴图
			if (Boolean.getBoolean("zlw.diag.boxer") && client.level != null && client.player != null) {
				BoxerSkeleton target = null;
				for (var e : client.level.entitiesForRendering()) {
					if (e instanceof BoxerSkeleton b && b.isAlive()) {
						target = b;
						break;
					}
				}
				if (target != null) {
					diagBoxerShotTicks++;
					if (diagBoxerShotTicks == 1) {
						diagBoxerOldCam = client.options.getCameraType();
						client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
						diagBoxerOldFov = client.options.fov().get();
						client.options.fov().set(30);
						diag("boxer cam now=" + client.options.getCameraType() + " fov=" + client.options.fov().get());
					}
					if (diagBoxerShotTicks == 34 && diagBoxerOldCam != null) {
						client.options.setCameraType(diagBoxerOldCam);
						diagBoxerOldCam = null;
						if (diagBoxerOldFov > 0) {
							client.options.fov().set(diagBoxerOldFov);
							diagBoxerOldFov = -1;
						}
					}
					if (diagBoxerShotTicks == 4) {
						net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(
							client.level.enabledFeatures(), client.player.canUseGameMasterBlocks(),
							client.level.registryAccess());
						var eggTab = net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.getValue(
							net.minecraft.resources.ResourceKey.create(
								net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB,
								net.minecraft.resources.Identifier.withDefaultNamespace("spawn_eggs")));
						boolean hasEgg = eggTab != null && eggTab.getDisplayItems().stream()
							.anyMatch(s -> s.getItem() == com.zaluanwuzhang.ZaluanwuzhangMod.BOXER_SKELETON_SPAWN_EGG);
						diag("boxer egg in spawn_eggs tab=" + hasEgg
							+ " total=" + (eggTab == null ? -1 : eggTab.getDisplayItems().size()));
					}
					net.minecraft.world.phys.Vec3 eye = client.player.getEyePosition();
					double dx = target.getX() - eye.x;
					double dy = (target.getY() + 1.25) - eye.y;
					double dz = target.getZ() - eye.z;
					float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
					float pitch = (float) (-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
					if (!Boolean.getBoolean("zlw.diag.boxernsaim")) {
						client.player.setYRot(yaw);
						client.player.setXRot(pitch);
					}
					client.player.setDeltaMovement(0.0, 0.0, 0.0);
					if (diagBoxerShotTicks == 62 || diagBoxerShotTicks == 96 || diagBoxerShotTicks == 110 || diagBoxerShotTicks == 124) {
						diag("boxer aim yaw=" + yaw + " pitch=" + pitch
							+ " dist=" + Math.sqrt(dx * dx + dz * dz));
						try {
							net.minecraft.client.Screenshot.grab(client, false);
							diag("boxer screenshot at " + diagBoxerShotTicks);
						} catch (Throwable t) {
							diag("boxer screenshot FAILED: " + t);
						}
					}
				}
			}
			// 临时诊断（-Dzlw.diag.ring=true）：俯拍整座拳击手擂台（触发前 / 触发后）
			if (Boolean.getBoolean("zlw.diag.ring") && client.level != null && client.player != null) {
				diagRingShotTicks++;
				if (diagRingShotTicks == 1) {
					diagRingOldCam = client.options.getCameraType();
					client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
					diagRingOldFov = client.options.fov().get();
					client.options.fov().set(80);
					client.options.pauseOnLostFocus = false;
				}
				// 截图前把创造物品栏之类的 GUI 关掉，免得糊住画面
				if (diagRingShotTicks == 135 || diagRingShotTicks == 195 || diagRingShotTicks == 255
						|| diagRingShotTicks == 315 || diagRingShotTicks == 375) {
					client.setScreenAndShow(null);
				}
				if (diagRingShotTicks == 140 || diagRingShotTicks == 200 || diagRingShotTicks == 260
						|| diagRingShotTicks == 320 || diagRingShotTicks == 380) {
					try {
						net.minecraft.client.Screenshot.grab(client, false);
						diag("ring screenshot at " + diagRingShotTicks);
					} catch (Throwable t) {
						diag("ring screenshot FAILED: " + t);
					}
				}
				if (diagRingShotTicks == 400 && diagRingOldCam != null) {
					client.options.setCameraType(diagRingOldCam);
					diagRingOldCam = null;
					if (diagRingOldFov > 0) {
						client.options.fov().set(diagRingOldFov);
						diagRingOldFov = -1;
					}
				}
			}
			// 临时诊断（-Dzlw.diag.berserk=true）：按实体状态截图（不依赖 tick 对齐）
			if (Boolean.getBoolean("zlw.diag.berserk") && client.level != null && client.player != null) {
				diagBerserkShotTicks++;
				if (diagBerserkShotTicks == 1) {
					client.options.fov().set(85);
					client.options.pauseOnLostFocus = false;
				}
				if (diagBerserkShotTicks % 40 == 0) {
					client.setScreenAndShow(null);
				}
				com.zaluanwuzhang.BerserkIronGolem bg = null;
				for (com.zaluanwuzhang.BerserkIronGolem e : client.level.getEntitiesOfClass(
						com.zaluanwuzhang.BerserkIronGolem.class,
						client.player.getBoundingBox().inflate(48.0D))) {
					bg = e;
					break;
				}
				if (bg != null && bg.isAlive()) {
					diagBerserkDeadTicks = 0;
					if (!diagBerserkShotBoss) {
						diagBerserkShotBoss = true;
						grabBerserk(client, "boss+transform");
					}
					if (bg.getExecTicks() > 0) {
						diagBerserkExecWas = true;
						if (diagBerserkShotExec < 5 && diagBerserkShotTicks % 9 == 0) {
							diagBerserkShotExec++;
							grabBerserk(client, "exec" + diagBerserkShotExec);
						}
					} else if (diagBerserkExecWas && !diagBerserkShotAfter) {
						diagBerserkShotAfter = true;
						grabBerserk(client, "after-exec");
					}
				} else if (diagBerserkShotBoss) {
					diagBerserkDeadTicks++;
					if (!diagBerserkShotDrop && diagBerserkDeadTicks > 3) {
						diagBerserkShotDrop = true;
						grabBerserk(client, "drop");
					}
				}
			}
			// 临时诊断（-Dzlw.diag.peach=true）：手里是桃木剑时截两张图，核对贴图不是紫黑格
			if (Boolean.getBoolean("zlw.diag.peach")) {
				net.minecraft.world.item.ItemStack heldItem = client.player.getMainHandItem();
				if (heldItem.getItem() == com.zaluanwuzhang.ZaluanwuzhangMod.PEACH_SWORD) {
					diagPeachTicks++;
					if (diagPeachTicks == 6 || diagPeachTicks == 14) {
						try {
							net.minecraft.client.Screenshot.grab(client, false);
							diag("peach screenshot at tick " + diagPeachTicks + " stack=" + heldItem);
						} catch (Throwable t) {
							diag("peach screenshot FAILED: " + t);
						}
					}
				}
			}
			// 临时诊断（-Dzlw.diag.bagclick=true）：走真实右键链路（gameMode.useItemOn → 发包 → 服务端 useOn）
			if (Boolean.getBoolean("zlw.diag.bagclick") && client.level != null && client.gameMode != null) {
				long gt = client.level.getGameTime();
				if (gt == 44 || gt == 48) {
					net.minecraft.core.BlockPos pos = gt == 44
						? client.player.blockPosition().offset(2, 0, 2)
						: client.player.blockPosition().offset(-2, 0, 2);
					net.minecraft.world.phys.BlockHitResult hit = new net.minecraft.world.phys.BlockHitResult(
						net.minecraft.world.phys.Vec3.atCenterOf(pos).add(0.0, 0.5, 0.0),
						net.minecraft.core.Direction.UP, pos, false);
					diag("bagclick gt=" + gt + " pos=" + pos
						+ " fluid=" + client.level.getFluidState(pos)
						+ " before=" + client.player.getMainHandItem());
					net.minecraft.world.InteractionResult r = client.gameMode.useItemOn(client.player,
						net.minecraft.world.InteractionHand.MAIN_HAND, hit);
					diag("bagclick gt=" + gt + " result=" + r + " after=" + client.player.getMainHandItem());
				}
			}
			// 临时诊断（-Dzlw.diag.tab=true）：核对水下TNT 进了"战斗""红石方块"、且不在"功能方块"
			if (Boolean.getBoolean("zlw.diag.tab") && client.level != null && client.player != null) {
				diagTabTicks++;
				if (diagTabTicks == 12) {
					net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(
						client.level.enabledFeatures(), client.player.canUseGameMasterBlocks(),
						client.level.registryAccess());
					for (String tabId : new String[] {"combat", "redstone_blocks", "functional_blocks",
							"tools_and_utilities"}) {
						var tab = net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.getValue(
							net.minecraft.resources.ResourceKey.create(
								net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB,
								net.minecraft.resources.Identifier.withDefaultNamespace(tabId)));
						long tnt = tab == null ? -1 : tab.getDisplayItems().stream()
							.filter(s -> s.getItem() == com.zaluanwuzhang.ZaluanwuzhangMod.UNDERWATER_TNT_ITEM).count();
						diag("tabcheck " + tabId + " total=" + (tab == null ? -1 : tab.getDisplayItems().size())
							+ " underwaterTnt=" + tnt);
					}
					diag("tabcheck done");
				}
			}
			// 临时诊断（-Dzlw.diag.sawshot=true）：手持锯子时截图，核对第一人称是剑的握法
			if (Boolean.getBoolean("zlw.diag.sawshot") && client.player != null) {
				if (client.player.getMainHandItem().getItem() == com.zaluanwuzhang.ZaluanwuzhangMod.SAW
						&& client.player.tickCount >= 40) {
					diagSawShotTicks++;
					if (diagSawShotTicks == 3 || diagSawShotTicks == 10) {
						diag("sawshot state cam=" + client.options.getCameraType() + " inv=" + client.player.isInvisible()
								+ " spec=" + client.player.isSpectator() + " hand=" + client.player.getMainHandItem());
						try {
							net.minecraft.client.Screenshot.grab(client, false);
							diag("sawshot at " + diagSawShotTicks);
						} catch (Throwable t) {
							diag("sawshot FAILED: " + t);
						}
					}
				}
			}
			// 双保险 1：KeyMapping 事件链
			while (SWITCH_TEAM_KEY.consumeClick()) {
				diag("consumeClick fired");
				ClientPlayNetworking.send(new SwitchTeamPayload());
				diag("sent via consumeClick");
			}
			// 双保险 2：SDL 物理轮询（SDL_GetKeyboardState 按 scancode 索引，KEY_N=17），边沿触发
			boolean down = InputConstants.isKeyDown(InputConstants.KEY_N);
			if (down && !nKeyDown) {
				nKeyDown = true;
				diag("isKeyDown(KEY_N=17) edge fired");
				ClientPlayNetworking.send(new SwitchTeamPayload());
				diag("sent via poll");
			} else if (!down) {
				nKeyDown = false;
			}
		});
		diag("tick handler registered, client init DONE");
	}
}
