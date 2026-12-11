# 凌乱且无条理 · Messy and Disorganized

一个给 **Minecraft 26.3（Fabric）** 做的“什么都往里塞”的模组。名字是实话：东西多、路子野，但每一样都能用。

> 作者：一名六年级学生，自己写 Java、自己画贴图、自己建模型。

---

## 环境要求

| 项 | 版本 |
|---|---|
| Minecraft | 26.3 |
| Fabric Loader | 0.20.1（代码最低要求 0.19.3） |
| Fabric API | 0.165.0+26.3 及以上 |
| Java | 25 |

把构建好的 `Messy-and-Disorganized-x.x.x.jar` 丢进 `.minecraft/mods/` 即可，客户端与服务端通用。

---

## 里面有什么

### 生物

- **厨师苦力怕** —— 近战 12 点伤害、随机左/右挥刀、免疫爆炸。**只在“废弃的餐厅”里由刷怪笼产出**，野外不会自然生成。死亡掉落 1 生牛肉 + 3 火药 + 2 菜刀。
- **拳击手骷髅** —— 会出拳的骷髅，拳套打它有专属成就。
- **智慧铁傀儡** —— 会垫方块、会躲闪、会摔倒，死亡时在脚下放冒烟 TNT。
- **疯狂史莱姆** —— 靠近就点燃烟花爆炸，死亡分裂成 3 只小的。
- **无名僵尸** —— 跑得快、带毒、会瞬闪。
- **狂暴铁傀儡** —— 更凶的版本，攻击带前摇与扫击。

### 武器与道具

- **菜刀**：12 点伤害，131 耐久。
- **拳套**：2 点伤害、0.4 秒连击、无击退。
- **刺拳**：4.5 点伤害，耐久耗尽后退化成拳套。
- **桃木剑**、**末地钠剑**、**锯子**、**轻锤**（坠落越高伤害越高）
- **标枪**（可投掷，50 格外击杀有成就）、**回旋镖**（画出弧线自动飞回手里）
- **粘液盾牌**（一次弹飞多只生物）、**封闭袋**（装岩浆/水/空气）
- **喷壶**、**生物烟花**（绑在生物背上点火飞天爆炸）、**焰火钩索**、**装瓶烟花**、**禁止光源**、**地刺**

### 末地钠系列（1.1.0 新增）

- **末地钠矿石**：地下生成的紫色矿石，挖到掉落末地钠。
- **末地钠工具**：剑、镐、铲、斧、锄一套，伤害与耐久对齐同级材料。
- **末地钠矛**：伤害是铁矛的 1.5 倍，其余手感与铁矛完全一致。
- **末地钠标枪**：耐久是铁标枪的 2 倍（500 点），投掷伤害同铁标枪；按住右键蓄力投掷，蓄力越久初速越快，命中生物扣 1 点耐久，耐久见底直接损毁；带忠诚会飞回手里。
- **7 种材质的标枪**（木 / 石 / 铜 / 铁 / 金 / 钻石 / 下界合金）都支持蓄力投掷，飞行时有专属模型与贴图。

### 附魔

- **爆炸附加**：打中生物会爆炸，且不炸自己
- **闪电附加**：砍中目标召唤雷电
- **冲锋**：左键攻击向前冲出，把敌人撞飞

### 结构

- **废弃的餐厅**：破败的餐厅废墟，柜台上放战利品箱（7 种食物、每格 1–15 个），两头各一个厨师苦力怕刷怪笼。
- **基岩房对抗竞技场**：红蓝两队对抗玩法。

### 成就

13 个普通成就 + 1 个隐藏彩蛋：

- **功夫再大也怕菜刀** —— 用菜刀砍死一只拳击手骷髅（隐藏在“谁才是拳击手”之后）

---

## 仓库结构

```
java/                    Java 源码（实体、物品、渲染、mixin）
assets/zaluanwuzhang/    贴图、模型、语言文件
data/zaluanwuzhang/      战利品表、结构、配方、成就、附魔
fabric.mod.json          模组元数据
zaluanwuzhang.mixins.json
tools/                   作者本地的打包与校验脚本
docs/                    展示截图
```

## 本地构建

仓库里没有 Gradle 工程，作者是用 `tools/make_jar.py` 直接调用 `javac` 打包的：

```bash
python tools/make_jar.py
```

脚本里的路径（JDK、Minecraft 客户端 jar、libraries）是作者本机环境写死的，**换机器需要自己改 `src` / `out` / `javac` 这几项**，再补上 Java 25 与对应版本的客户端 jar。

## 许可

MIT，见 [LICENSE](LICENSE)。

---

# Messy and Disorganized

A grab-bag Fabric mod for **Minecraft 26.3**. Written and drawn by a 6th-grader.

**Requires** Minecraft 26.3, Fabric Loader 0.20.1+, Fabric API, Java 25.

**Highlights** — Chef Creeper (12 damage, dual cleavers, explosion-proof, spawns *only* inside the Abandoned Restaurant structure), Boxer Skeleton, Wise Iron Golem, Crazy Slime, Nameless Zombie, Berserk Iron Golem; Cleaver / Knuckles / Spiked Knuckles / Peach Wood Sword / Javelin / Boomerang / Saw / Slime Shield / Sealed Bags / Sprayer and more; the **Ender Sodium** set (ore, sword/pickaxe/shovel/axe/hoe, Spear at 1.5× iron-spear damage and Javelin with 2× iron-javelin durability and charged throwing); Explosive, Lightning and Charge enchantments; the Abandoned Restaurant and the Bedrock Arena structures; and a hidden easter-egg advancement *“Even Kung Fu Fears a Cleaver”*.

Licensed under MIT.
