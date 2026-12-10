package com.zaluanwuzhang.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 物品栏预览用的临时实体没有走 level 注册流程，id 未分配时 Entity.getId() 会抛异常，
 * 而原版实体渲染器（LivingEntityRenderer.extractRenderState）会读 id。这里开一个 setter。
 */
@Mixin(Entity.class)
public interface EntityIdAccessor {
	@Accessor("id")
	void zaluanwuzhang$setEntityId(int id);
}
