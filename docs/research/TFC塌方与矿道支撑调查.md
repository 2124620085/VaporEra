# TFC 塌方与矿道支撑调查

> 2026-11-02。目标：为 VaporEra 强化“人工矿道支撑”玩法提供源码级依据与设计选项。
> 源码版本：本地 `TerraFirmaCraft-1.21.x`（NeoForge 21.1.234 分支，对应模组 4.2.12）。

## 1. 结论摘要

TFC 4.2.12 的支撑系统比手册描述的更“粗”，可以概括成三句话：

1. **一根水平支撑梁 = 一个 9×5×9 的隐形保护立方体。** 判定只看距离，不看墙、不看隧道截面、不看立柱；垂直支撑柱本身**不提供任何支撑范围**。
2. **塌方触发是“每挖一块天然岩石/矿石掷一次骰子”。** 默认 10% 真塌方、35% 假塌方；与隧道跨度、岩石种类、深度、支架数量都无关。
3. **塌方一旦开始，所有支撑立即失效。** 以 3–18 格半径连锁扩散，每块 55% 概率继续塌，落石伤害 2 点/格、最高 20 点（10 颗心）。

因此原版“支撑玩法”目前只有两个决策：**放不放水平梁、放多密**。没有跨度、承重、损耗、预警、维修，也没有“哪种木材/岩石更结实”的差异。

要做到“更强、更写实”，最稳妥的路线是**新增一套与 TFC 并存的矿道支架体系**（不改 TFC 源码），把跨度、顶板压力、岩性、预警、失效、维修做出来；是否进一步改造 TFC 原生横梁，作为第二阶段再议。

---

## 2. TFC 原始机制（源码级）

### 2.1 触发：每次挖石头/矿石独立掷骰

入口：`ForgeEventHandler.onBlockBroken(BlockEvent.BreakEvent)` → `CollapseRecipe.tryTriggerCollapse(level, pos)`。

- 只有方块在 `#tfc:can_trigger_collapse`（= `#c:ores` + `#c:stones`）时才掷骰。
- 真塌方概率：`collapseTriggerChance`，默认 **0.10**。
- 假塌方概率：真塌方失败后再掷一次 `collapseFakeTriggerChance`，默认 **0.35**。假塌方只播放岩石滑动音效 + 方块碎屑粒子，不真的塌。
- 触发后，以被挖方块为中心扫描约 **9×3×9**（X/Z 半径 2–4，Y 半径 1–2）的范围，找“未被支撑”的位置；找到第一个能作为塌方起点的位置就开塌。
- 起点条件 `canStartCollapse`：
  - 方块在 `#tfc:can_start_collapse`（= `#c:ores` + `#c:stones/raw`，即原矿/天然岩石）；
  - 且下方可以直接塌进去（不是完整固体），或下方是非完整碰撞方块（台阶/楼梯），或下方在 `#tfc:not_solid_supporting`（默认是平滑岩石）。

源码：`common/recipes/CollapseRecipe.java:81-152`、`config/ServerConfig.java:633-645`。

> 注意：源码里**没有**“天然洞穴顶板自动承重”的特殊判定。手册说自然洞穴顶部无需支撑，但 `canStartCollapse` 只检查下方；顶板下方是空气时，它本身就是合法塌方起点。实际游戏里洞穴顶板仍可能被挖塌，手册这句话更接近体感描述，而不是代码保护。

### 2.2 支撑判定：只看水平梁的 9×5×9 立方体

数据文件：`src/generated/resources/data/tfc/tfc/support/horizontal_support_beam.json`

```json
{
  "ingredient": ["tfc:wood/horizontal_support/..."],
  "support_up": 2,
  "support_down": 2,
  "support_horizontal": 4
}
```

- 只有**水平支撑梁**有支撑数据；垂直支撑柱不在 `tfc:support` 里，所以它本身不保护任何方块。
- `Support.canSupport` 只比较坐标差：`|dx| ≤ 4`、`-2 ≤ dy ≤ 2`、`|dz| ≤ 4`。也就是以梁为中心 **9×5×9** 的所有方块都算被支撑，**穿墙也生效**。
- `Support.isSupported` 会在这个范围里找任意一根梁；`findUnsupportedPositions` 则一次性标记一片区域。
- 支撑数据是数据包驱动的：新增 `data/<命名空间>/tfc/support/*.json` 就能给自定义方块加支撑范围；`Support.MANAGER` 会加载所有命名空间。但 `BlockIngredient` 只认方块/方块标签，**不认方块状态**，所以无法靠“梁变成损坏状态”自动退出支撑判定——要么换方块，要么走 Mixin。

源码：`util/data/Support.java`、`common/blocks/wood/HorizontalSupportBlock.java`、`common/blocks/wood/VerticalSupportBlock.java`。

### 2.2.1 支撑范围能改吗？能，而且可以按方块分别设置

结论：**可以，不需要改 TFC 源码**。支撑范围是数据包驱动的，每个支撑方块可以有自己的范围。

数据文件：`data/<任意命名空间>/tfc/support/<名字>.json`

```json
{
  "ingredient": ["vaporeora:copper_support"],
  "support_up": 3,
  "support_down": 3,
  "support_horizontal": 5
}
```

关键机制（`util/data/Support.java`）：

- `Support.CODEC` 的三个范围字段都是普通 `Codec.INT`，**没有上限校验**；只要写正整数，游戏就会按这个范围算。
- `Support.get(BlockState)` 只判断方块是否匹配 `ingredient`，**不看方块朝向**。所以垂直的“支撑柱”也可以作为支撑源；TFC 原版只是碰巧只把水平梁写进了支撑数据。
- 每个匹配方块都会以自身为中心生成一个支撑盒：
  `(2 × support_horizontal + 1) × (support_up + support_down + 1) × (2 × support_horizontal + 1)`
  例如 `5 / 3 / 3` = **11×7×11**。
- 如果支撑柱像 TFC 垂直支撑一样自动放 3 格高，那么 3 个方块各自生成支撑盒，叠加起来会更高。
- `Support.updateMaximumSupportRange()` 会取**所有**支撑定义里的最大值，作为全局扫描范围。也就是说，只要加入一个 `horizontal=7` 的支撑，之后所有支撑检查（包括原版木梁）都会按更大的体积扫描。这是“范围越大越卡”的根源。
- 数据管理器 `Support.MANAGER` 的目录是 `tfc/support`，`SimpleJsonResourceReloadListener` 会扫描所有命名空间，所以 `data/vaporeora/tfc/support/*.json` 会被同时加载到客户端和服务端。

单次 `Support.isSupported` 的扫描体积（用于判断客户端岩石粒子开销）：

| 范围 H/U/D | 支撑盒 | 单次检查位置数 | 相对原版 |
|---|---|---|---|
| 原版 4/2/2 | 9×5×9 | 9×9×5 = 405 | 1× |
| 铜 5/3/3 | 11×7×11 | 11×11×7 = 847 | 2.1× |
| 钢 6/4/3 | 13×8×13 | 13×13×8 = 1352 | 3.3× |
| 钢筋混凝土 7/5/4 | 15×10×15 | 15×15×10 = 2250 | 5.6× |

> 建议：如果不想明显增加客户端岩石粒子的开销，最高一级的范围尽量控制在 `horizontal=6` 左右；`7` 也能用，但要知道它会让所有支撑检查变贵。范围数值后续可以随时改 JSON，不需要改代码。

### 2.3 塌方扩散：半径 3–18，每块 55%

`CollapseRecipe.startCollapse`：

- 半径 = `collapseMinRadius`（3）+ 随机 `0..collapseRadiusVariance-1`（默认方差 16）→ **3–18 格**。
- 从中心下方 4 格开始，扫描半径范围内的每一列，向上最多 8 格；找到“上方有可塌方块、下方已空”的位置就开始塌。
- 每块塌方概率 `collapsePropagateChance` = **0.55**；塌掉后把上方一格加入下一轮。
- `WorldTracker.tick` 每 10 个随机 tick 处理一次，半径平方每轮 ×0.8，逐渐收敛。
- 落石实体 `TFCFallingBlockEntity`：伤害 2 点/格，最高 20 点；能压碎同等或更低韧性的方块（天然岩石/圆石韧性 2，基岩 4）。

源码：`common/recipes/CollapseRecipe.java:162-240`、`util/tracker/WorldTracker.java:145-175`、`common/entities/misc/TFCFallingBlockEntity.java`。

### 2.4 支撑梁的放置规则

- 垂直支撑：放在固体地面上，一次最多自动向上放 3 格；下方必须是支撑梁或完整固体面。
- 水平支撑：必须连接两根垂直支撑，间距最多 5 格；每格消耗 1 根梁；任一端被拆或十字方向不完整时，梁会消失。
- 水平梁本身在方块的上半部（y=10–16 px），模型是“卡在两根柱子之间的横梁”。

源码：`HorizontalSupportBlock.setPlacedBy/updateShape/getHorizontalDistance`、`VerticalSupportBlock.setPlacedBy/updateShape`。

### 2.5 矿石降级

塌方配方 `data/tfc/recipe/collapse/`：

- 富矿 → 普通矿 → 贫矿 → 圆石；
- 天然岩石、平滑岩石、裂纹砖、贫矿 → 对应圆石；
- 非金属矿（石膏、辰砂、钻石等）→ 圆石。

源码：`data/tfc/recipe/collapse/ore/*`、`data/tfc/recipe/collapse/rock/cobble/*`。

### 2.6 相关标签与配置

| 名称 | 内容 | 作用 |
|---|---|---|
| `#tfc:can_trigger_collapse` | `#c:ores`、`#c:stones` | 挖这些方块会掷塌方骰 |
| `#tfc:can_start_collapse` | `#c:ores`、`#c:stones/raw` | 能作为塌方起点 |
| `#tfc:can_collapse` | `#c:ores`、`#c:stones`、`#c:stones/smooth`、`#c:stones/spike` | 塌方扩散时会被吃掉 |
| `#tfc:support_beams` | 所有木水平/垂直支撑 | 支撑梁连接判定 |
| `#tfc:not_solid_supporting` | `#c:stones/smooth` | 平滑岩石不能算“下方固体支撑” |
| `#tfc:toughness_1/2/3` | 木炭堆/石头/基岩 | 落石能压碎什么 |

配置键（`config/…/tfc-server.toml`，默认值）：

| 键 | 默认 | 含义 |
|---|---|---|
| `collapseTriggerChance` | 0.10 | 挖石头触发真塌方 |
| `collapseFakeTriggerChance` | 0.35 | 假塌方 |
| `collapsePropagateChance` | 0.55 | 每块连锁概率 |
| `collapseExplosionPropagateChance` | 0.30 | 爆炸引发塌方的连锁概率 |
| `collapseMinRadius` | 3 | 最小半径 |
| `collapseRadiusVariance` | 16 | 半径方差 |
| `enableExplosionCollapsing` | true | 爆炸是否引发塌方 |
| `enableChiselsStartCollapses` | true | 凿子是否触发塌方 |

---

## 3. 现有机制的“不写实”点

| 现象 | 源码原因 | 玩家感受 | 可强化方向 |
|---|---|---|---|
| 一根梁保护 9×5×9，穿墙生效 | `Support.canSupport` 只比坐标差 | 在隔壁隧道放一根梁，这边也安全 | 改成“隧道截面/视线/同空腔”判定 |
| 竖柱不提供支撑 | 垂直支撑不在 `tfc:support` 数据里 | 立柱只是横梁的“挂钩”，本身不承重 | 让立柱参与承重，横梁把载荷传给两端立柱 |
| 挖什么石头都一样 | 触发概率固定，不看岩性/跨度/深度 | 花岗岩和页岩一样危险，宽洞和窄洞一样安全 | 岩性系数、跨度系数、顶板厚度、深度压力 |
| 支撑不会坏 | 支撑方块没有耐久/载荷 | 放下去就永久安全，没有维护 | 承重上限、开裂、断裂、维修 |
| 塌方开始后支撑无效 | `startCollapse` 注释明确“supports are ignored” | 精心支护的矿道仍可能被旁边一处塌方吃掉 | 让支撑在扩散阶段也提供抵抗/截断 |
| 假塌方 35% | 固定概率 | 频繁听到塌方声但什么都没发生 | 改为“应力预警”而不是纯随机假音效 |
| 木材种类无差异 | 支撑数据只按方块列表，数值统一 | 橡木和红木一样强 | 木种/加固等级差异 |
| 天然洞穴顶板并不真正安全 | `canStartCollapse` 只看下方 | 手册说安全，实际可能塌 | 明确规则或给天然顶板真实支撑 |

---

## 4. 强化方案

### 方案 A：只调数值（数据包 + 配置）

- 覆盖 `horizontal_support_beam.json` 的 `support_up/down/horizontal`；
- 改 TFC 服务端配置的触发/连锁概率、半径。
- **优点**：成本最低，不改代码。
- **缺点**：只能调“范围/概率”，做不出跨度、承重、损耗、预警、维修；而且覆盖 TFC 同名数据文件的优先级依赖模组加载顺序，不够稳。

### 方案 B：新增“矿道支架”体系（推荐第一版）

不改 TFC 源码，新增一套并存的支架方块/物品，用自己的服务端逻辑算承重；同时把这些方块注册进 `tfc:support` 数据，让它们在 TFC 原生塌方判定里也算“支撑”。

#### B.1 玩法循环

1. 挖出矿道 → 顶板开始积累“压力”；
2. 玩家在矿道里立柱子、架横梁（可复用 TFC 的垂直/水平支撑，或新支架）；
3. 支架把顶板压力分担掉；跨度越小、岩性越硬、支架等级越高，能撑的面积越大；
4. 压力接近上限时：掉灰、吱呀声、梁上出现裂纹/粒子；
5. 超过上限：支架断裂 → 局部塌方（复用 TFC 的落石实体和矿石降级）；
6. 玩家用木料/铁件维修，或换更高级支架。

#### B.2 支架类型（草案）

| 类型 | 材料 | 基础承重 | 最大跨度 | 定位 |
|---|---|---|---|---|
| 木支架 | 任意原木/木板 | 100 | 4 | 早期，浅层 |
| 加固木支架 | 木支架 + 铁箍/铁钉 | 180 | 5 | 中期 |
| 铁支架 | 锻铁 | 350 | 6 | 深层 |
| 钢支架 | 钢 | 600 | 8 | 后期，深井主巷道 |
| 石拱/砖拱 | 石砖/耐火砖 | 高抗压、怕侧向力 | 5 | 永久巷道，可选的后续 |

> 第一版建议只做“木支架”一种，把承重/预警/失效/维修跑通，再扩等级。

#### B.3 承重公式（草案，全部可配置）

```text
顶板压力 = Σ(顶板方块重量) × 岩性系数 × 深度系数
支架承重 = 基础承重 × 等级系数 × 跨度系数

跨度系数 = (标准跨度 / 实际跨度)^2     // 跨度越大，承重下降越快
```

- 顶板方块重量：天然岩石 1.0、矿石 1.2、平滑岩石 1.1；只统计支架覆盖的隧道截面（宽 × 高 × 纵深）。
- 岩性系数：花岗岩/石英岩 0.8（结实）、安山岩/玄武岩 1.0、石灰岩/白垩 1.2、页岩/板岩 1.4（易塌）。
- 深度系数：y≥0 为 1.0；每深 20 格 +5%（可关闭）。
- 矿石/水/裂隙：顶板含矿石 +0.2/块，含水 +0.3/块（可关闭）。
- 预警线：60% 掉灰、80% 吱呀+裂纹、100% 进入断裂倒计时（默认 5 秒）。
- 断裂：横梁消失/变成损坏梁，顶板按支架覆盖范围局部塌方；相邻支架承重 +25%，可能连锁。

#### B.4 与 TFC 共存

- 新支架方块加入 `#tfc:support_beams`（连接判定）和自定义 `tfc:support` 数据（原生塌方保护）。
- 支架断裂时，把梁替换成“损坏的梁”方块（不在支撑数据里），TFC 原生判定自然失效；再调用 `CollapseRecipe.startCollapse` 或直接生成 `TFCFallingBlockEntity` 触发局部塌方。
- 这样不需要 Mixin，也不会改变 TFC 原版横梁的行为。

#### B.5 实现边界

- 纯服务端逻辑 + 方块实体/存档数据；客户端只做裂纹、粒子、音效、检测提示。
- 性能：只对玩家附近（如 64 格）的支架定时计算；方块变化时增量重算，不做全图扫描。
- 不改 TFC 的 10%/35% 触发概率；如果希望整体更危险/更安全，让玩家改 TFC 配置，或我们提供“压力系统”作为额外层。

### 方案 C：改造 TFC 原生支撑（Mixin）

- 注入 `Support.isSupported` / `CollapseRecipe.tryTriggerCollapse` / `startCollapse`，把原版横梁也变成“有方向、有承重、有损耗”的支撑。
- **优点**：一套系统管所有支撑，最统一。
- **缺点**：需要给项目加 Mixin 配置；TFC 更新时容易断；调试成本高；对不懂代码的维护者不友好。
- **建议**：除非用户明确要求“原版木梁也必须按新规则工作”，否则不做第一版。

### 方案 D：混合路线（推荐）

1. **P1**：方案 B 的最小版本（木支架 + 承重/预警/失效/检测）。
2. **P2**：加支架等级、维修、连锁、HUD/检测锤。
3. **P3**：如果确实需要，再评估方案 C（改造原版横梁）或数据包覆盖。

---

## 5. 第一版建议范围（最小可玩）

**做：**

- 一种“木支架”方块（可先复用 TFC 水平支撑梁的外观/连接逻辑，或做独立方块）。
- 跨度 + 顶板压力 + 岩性系数的承重计算。
- 60%/80% 两级预警（粒子 + 音效），100% 断裂并触发局部塌方。
- 右键检测（显示当前承重百分比/跨度/岩性），可用现有锤子或新检测物品。
- 配置项：承重倍率、预警阈值、断裂延迟、深度系数开关。
- 接入 `tfc:support` 数据，保证原生塌方判定也认它。

**暂不做：**

- 铁/钢/石拱等级（先跑通木支架）。
- 全图/全矿道网络计算（先做单跨）。
- 改造 TFC 原生横梁（Mixin）。
- 复杂 UI/3D 裂纹模型（先用粒子/音效/方块状态）。

---

## 6. 需要用户确认

1. “更强”指的是**支架更可靠/更耐用**，还是**塌方更有压力、更硬核**？还是两者都要？
2. 是否接受“新增一套支架体系、与原版 TFC 横梁并存”？还是必须让原版横梁也按新规则工作？
3. 第一版是否只做木支架，还是直接做木→加固木→铁→钢的等级？
4. 支架失效的表現：先预警再局部塌方，还是直接断裂掉落材料？是否需要“可维修”？
5. 是否要把“岩性差异/深度压力/矿石削弱顶板”作为第一版内容，还是先只做跨度+承重？

---

## 7. 源码索引

| 主题 | 文件 |
|---|---|
| 塌方触发/扩散 | `common/recipes/CollapseRecipe.java` |
| 支撑判定 | `util/data/Support.java` |
| 水平/垂直支撑梁 | `common/blocks/wood/HorizontalSupportBlock.java`、`VerticalSupportBlock.java` |
| 塌方事件 | `util/events/CollapseEvent.java` |
| 持续塌方状态 | `util/tracker/Collapse.java`、`WorldTracker.java` |
| 落石实体 | `common/entities/misc/TFCFallingBlockEntity.java` |
| 挖方块入口 | `ForgeEventHandler.java:onBlockBroken` |
| 凿子触发 | `common/items/ChiselItem.java` |
| 原始岩石粒子预警 | `common/blocks/rock/RawRockBlock.java` |
| 配置 | `config/ServerConfig.java:633-645` |
| 支撑数据 | `src/generated/resources/data/tfc/tfc/support/horizontal_support_beam.json` |
| 塌方配方 | `src/generated/resources/data/tfc/recipe/collapse/` |
| 手册（中文） | `src/main/resources/assets/tfc/patchouli_books/field_guide/zh_cn/entries/core_mechanics/support_beams.json` |
