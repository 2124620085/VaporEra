# Pyrotech 生产设备与"无 UI"交互调查（切割机移植参考）

> 调查日期：2026-11-25
> 参考源码：`E:\下载处\参考源代码\pyrotech-1.12-master`（Apache-2.0）
> 目的：为把 Pyrotech 的切割机（Sawmill，直译"锯木机"）移植到本项目做前期调查。
> 说明：Pyrotech 的交互框架来自依赖库 Athenaeum，本地没有该库源码。凡是推断内容都标了"推断"，其余均来自 Pyrotech 源码、指南书或配置。

---

## 1. 一句话结论

Pyrotech 的生产设备全部**没有 GUI**：机器把"槽位"做成世界里的可点击区域，物品模型直接摆在机器上，操作只靠右键和"潜行 + 滚轮"，进度靠模型旋转、粒子、音效和方块点亮状态表达。切割机是这套做法里最完整、最适合当模板的一台设备。

---

## 2. 生产设备总览

Pyrotech 的设备分散在 `modules/tech/basic`、`modules/tech/machine`、`modules/tech/refractory`、`modules/tech/bloomery` 等包中。按运作方式可以分成四类：

| 类别 | 代表设备 | 能量/条件 | 无 UI 的关键点 |
|---|---|---|---|
| 手工工作台 | 工作台、铁砧、砍柴墩、营火、晾晒架、浸泡桶、压实桶、堆肥箱 | 玩家操作/时间/天气 | 物品摆在桌面上，右键逐个放取；无菜单 |
| 燃烧机器 | 石/砖 坩埚、窑、烤炉、**切割机** | 固体燃料持续燃烧 | 正面投燃料 + 打火点燃；顶部放原料/工具；结果直接回到世界里 |
| 机械机器 | 踏锤、机械压实箱、石漏斗、机械撒肥机、机械风箱 | 齿轮（cog）或红石 | 齿轮本身也是插在机器上的物品 |
| 多格结构 | 蜂巢窑（bloomery）、耐火炉 | 燃料 + 结构成型 | 结构由世界方块组成，右键投料 |

整个模组**没有任何 `Gui` / `Container` 类**（已用 `find` 验证，只有同名误报）。这是刻意的设计，不是遗漏：玩家永远留在世界里操作，不需要打开界面读数字。

---

## 3. "无 UI"到底是怎么实现的

### 3.1 三层结构

1. **方块层** `IBlockInteractable`
   - 重写 `onBlockActivated`，把右键转成 `interact(IInteraction.EnumType.MouseClick, ...)`。
   - 重写 `collisionRayTrace`，在原版方块碰撞盒之外，再把鼠标射线和"交互盒"求交（`interactionRayTrace`）。
   - 交互盒用**方块局部坐标**的 `AxisAlignedBB`，允许超出方块体积（切割机的输入区就能伸到方块上方 4 像素甚至更高）。
2. **方块实体层** `ITileInteractable`
   - 保存一个 `IInteraction[]` 数组，按顺序尝试；第一个返回 `true` 的交互消费这次点击。
   - `getTileFacing` 把朝向告诉框架，所有交互面会自动随方块旋转。
3. **交互对象层** `IInteraction`
   - 每种交互是一个小对象：命中面、命中盒、验证规则、执行动作、渲染方式。
   - 常用实现：
     - `InteractionItemStack`：物品槽（放入/取出/数量显示/世界内渲染）。
     - `InteractionUseItemBase`：用指定物品触发（打火石、火焰弹）。
     - `InteractionBucketBase`：流体容器（水桶灭火）。
   - 交互类型有 `MouseClick`、`MouseWheelUp`、`MouseWheelDown`。滚轮在客户端由 `InteractionMouseScrollEventHandler` 捕获并发 `CSPacketInteractionMouseWheel` 包到服务端（这是为了服务端权威）。
   - 自定义渲染：实现 `IInteractionRenderer`，就能把槽里的物品做成旋转、摇摆、缩放等动画（切割机的锯片就是这么转起来的）。

### 3.2 操作语义（确认自 Pyrotech 指南书 + 代码）

指南书原文（`patchouli_books/.../survive/introduction.json`）：

> while looking at a Pyrotech inventory, **sneak** to display item quantities; **sneak + scroll** to insert or extract small amounts of items.

结合代码用法，实际手感是：

| 操作 | 结果 |
|---|---|
| 瞄准槽位 + 手持物品 + 右键 | 放入（整叠，受槽位上限限制） |
| 瞄准槽位 + 空手 + 右键 | 取出（整叠） |
| 潜行 + 滚轮上/下 | 少量放入 / 少量取出（一次一个） |
| 潜行时看向槽位 | 显示物品数量文字 |
| 非槽位区域右键 | 交给方块自身的逻辑（点燃、加油等） |

> 推断部分：`InteractionItemStack` 每次点击的精确放入数量由 Athenaeum 实现决定，本地无源码；上面的"整叠/逐个"来自指南书描述与 Pyrotech 各设备的用法。

### 3.3 世界内渲染

- `InteractionItemStack` 默认会渲染槽里的物品模型，并可显示数量。
- 渲染位置由 `Transform`（平移 + 旋转 + 缩放）描述，坐标系是方块局部坐标。
- 切割机给锯片单独写了 `MillInteractionBladeRenderer`：锯片竖着插在机器上，工作时按 `(世界时间 % 360 + partialTicks) * 64` 度绕 Z 轴旋转，视觉上就是在高速转。
- 客户端会渲染"玩家手上拿着、还没放下"的物品预览（additive pass），让玩家知道放进去会是什么样。

### 3.4 上层方块转发

两格高的机器，顶层不需要复制一套逻辑：

- 顶层方块实体只是 `TileCapabilityDelegate`，把物品/流体能力转发给下方方块（`DOWN` → `UP`）。
- 顶层方块的 `isExtendedInteraction()` 返回 true，方块层把点击的 `hitY` 加 1 后转给底层方块实体，于是顶层命中和底层命中用同一套交互盒。

---

## 4. 切割机解剖（重点）

### 4.1 方块结构

- **两格高**：下半块是机器本体（模型、方块实体、交互都在这里），上半块是一圈很矮的"台沿"（碰撞盒只有 1~15/16 的 XZ、0~4/16 的高度）。
- 方块状态：`facing`（水平四向）+ `type`（`top` / `bottom` / `bottom_lit` / `bottom_dormant`）。点亮状态直接改方块状态，因此不需要发额外网络包就能看见"在烧"。
- 放置时自动在上方放顶层；需要两格空间；破坏任意一半会把另一半一起移除，只掉一个物品（顶层不掉落）。
- 顶层方块的物品能力转发给底层。

### 4.2 交互映射表

以下都以"机器正面朝向玩家"为前提（放置时自动朝玩家）：

| 位置 | 命中区域 | 手持 | 结果 |
|---|---|---|---|
| 正面 | 整块 | 任意燃料 | 放入燃料（石机 16 个上限 / 砖机 32 个） |
| 正面 | 整块 | 打火石 | 点燃 |
| 正面 | 整块 | 火焰弹 | 点燃并消耗 1 个 |
| 正面 | 整块 | 水桶等 | 灭火 |
| 顶部悬浮区 | X/Z 1~15/16，Y 从台面向上约 4 像素 | 锯片 | 装刀；机器在转时会受到 3 点伤害 |
| 顶部悬浮区 | 同上 | 配方原料 | 放料（最多 8 个） |
| 顶部悬浮区 | 同上 | 空手 | 先收产物、再收原料；都空时取出锯片（在转时会受伤） |
| 顶部悬浮区 | 同上 | 潜行 + 滚轮 | 逐个取放 |
| 站在顶层 | 顶层方块 | — | 机器在转时每秒受到 3 点伤害 |

交互数组的顺序是：灭火 → 打火石 → 火焰弹 → 燃料 → 输入/输出 → 锯片。因为输入/输出和锯片共用同一个顶部命中盒，所以**必须先清空输入/输出，空手再点一次才能取下锯片**。

### 4.3 工作循环

1. 玩家点燃（有燃料才会真正进入点燃状态）。
2. 每个 tick 消耗 1 点燃烧时间；燃烧时间耗尽时从燃料槽取下一个燃料。
3. 每个输入物品对应一个配方周期，周期结束：
   - 扣 1 个输入；
   - 把产物放进输出槽；
   - 按配方产出木屑；
   - 扣锯片 1 点耐久（耐久归零则锯片损坏、播报音效、消失）。
4. 风箱吹风会累积"风量"，按概率额外推进进度（石机 1.0 倍、砖机 1.5 倍，风量衰减 2%/tick 与 1%/tick）。
5. `KEEP_HEAT`：石机为 false（火会一直烧着等料），砖机为 true（空闲约 50 tick 后自动熄灭，需要重新点燃）。
6. **输出槽 0 有物品时拒绝新输入**——这是无 UI 情况下防止产物无限堆积的保险。

### 4.4 锯片体系（核心设计）

锯片不只是耐久条，它还是**配方档次条件**。同一份原料配不同锯片，产出数量、耗时、木屑都不同：

| 锯片 | 耐久 | 石机产出 | 石机耗时 | 木屑 |
|---|---|---|---|---|
| 石 | 32 | 1 | 12 秒 | 4 |
| 燧石 / 骨 | 150 | 2 | 8 秒 | 2 |
| 铁 / 黑曜石 | 500 | 2 | 6 秒 | 1 |
| 金 | 32 | —（砖机可用） | — | — |
| 钻石 | —（砖机可用） | 3 | 8 秒 | 1 |

砖机额外支持石头切割（石头 → 台阶等）：铁/黑曜石锯片 64 秒，钻石锯片 32 秒。

### 4.5 配方与产物

- 石机：木板、木棍、涂焦油木板；并继承砍柴墩的"原木 → 木板"类配方。
- 砖机：石头 → 台阶/砖等；并继承石机的配方。
- 木屑：每个配方产 0~4 个，在机器周围 3×3×3 的空位随机放置；已有木屑时升级成"木屑堆"方块（最高 8 级）。

### 4.6 自动化（可关闭）

- 顶面：输入物品能力。
- 底面：输出物品能力。
- 四个水平面：燃料。
- 石机和砖机默认都开启，配置项 `ALLOW_AUTOMATION` 可关。

### 4.7 没有 GUI，进度和状态怎么让人看见

这是移植时最容易被忽略、但决定手感的部分。Pyrotech 用了六层反馈：

1. **方块状态**：底方块在点燃时切成 `bottom_lit`，发光等级 9。
2. **世界内模型**：锯片一直在转；输入物品摆在刀上方。
3. **粒子**：
   - 工作时每 tick 从顶部喷 8 个输入物品的破坏粒子（方块用方块碎屑，物品用物品碎屑）；
   - 点燃时正面冒火和烟；
   - 可选"进度粒子"每 40 tick 在机器上方冒一次。
4. **音效**：空闲嗡嗡声、工作时长短两种切削声、配方完成声。
5. **调试/辅助**：Athenaeum 配置 `SHOW_INTERACTION_BOUNDS` 可以把所有交互盒画出来（做移植时非常有用）。
6. **外部信息栏**：TOP / WAILA 插件显示输入、锯片、燃料、输出和进度条。**Pyrotech 本身不提供这条信息**——它依赖玩家装这些 mod。

### 4.8 关键数值

| 项目 | 石机 | 砖机 |
|---|---|---|
| 输入上限 | 8 | 8 |
| 燃料上限 | 16 | 32 |
| 燃料燃烧倍率 | 1.0 | 2.0 |
| 空闲保温 | 否 | 是 |
| 刀伤 | 3 | 3 |
| 风箱倍率 / 衰减 | 1.0 / 2% | 1.5 / 1% |
| 自动化 | 开 | 开 |

### 4.9 关键文件索引

| 关注点 | 文件（相对 `pyrotech-1.12-master/src/main/java/...`） |
|---|---|
| 方块基类（两格、点燃、命中转发） | `modules/tech/machine/block/spi/BlockCombustionWorkerStoneBase.java` |
| 切割机方块基类（刀伤、粒子） | `modules/tech/machine/block/spi/BlockSawmillBase.java` |
| 石机 / 砖机方块 | `modules/tech/machine/block/BlockStoneSawmill.java`、`BlockBrickSawmill.java` |
| 切割机方块实体（槽位、交互、木屑、耐久） | `modules/tech/machine/tile/spi/TileSawmillBase.java` |
| 燃烧机实体（燃料、点火、风量、配方计时） | `modules/tech/machine/tile/spi/TileCombustionWorkerStoneBase.java` |
| 输入/输出槽与收取逻辑 | `modules/tech/machine/tile/spi/TileCombustionWorkerStoneItemInItemOutBase.java` |
| 输入槽过滤 | `modules/tech/machine/tile/spi/TileCombustionWorkerStoneItemInBase.java` |
| 工人 tick 主循环 | `library/spi/tile/TileEntityDataWorkerBase.java`、`TileCombustionWorkerBase.java` |
| 锯片物品 | `modules/tech/machine/item/ItemSawmillBlade.java` |
| 配方 | `modules/tech/machine/recipe/StoneSawmillRecipe.java`、`recipe/spi/MachineRecipeBaseSawmill.java` |
| 配方注册（档次/产量/木屑） | `modules/tech/machine/init/recipe/StoneSawmillRecipesAdd.java`、`BrickSawmillRecipesAdd.java` |
| 锯片世界渲染 | `modules/tech/machine/client/render/MillInteractionBladeRenderer.java` |
| 上层能力转发 | `modules/tech/machine/tile/spi/TileCapabilityDelegateMachineTop.java` |
| 配置 | `modules/tech/machine/ModuleTechMachineConfig.java` |
| 无 UI 操作说明 | `src/main/resources/assets/pyrotech/patchouli_books/book/en_us/entries/survive/introduction.json` |

---

## 5. 移植到 vaporeora（1.21.1 NeoForge + TFC）的映射

### 5.1 必须重写的部分

| Pyrotech 1.12 做法 | 本项目 1.21.1 的做法 |
|---|---|
| Athenaeum `IInteraction` 框架 | 没有等价库，需要自己实现一套小的"槽位交互"（下节给结构） |
| `collisionRayTrace` + 局部 AABB 命中 | `BlockBehaviour#getShape` / `useItemOn` 的 `BlockHitResult`；或顶层 marker 方块转发 + 命中点局部坐标分派 |
| `onBlockActivated` | `useItemOn`（手持物品）+ `useWithoutItem`（空手） |
| `IBlockInteractable.interact` | 一个统一的 `interactSlot(player, hand, slotId, hit)` 方法 |
| TileData 网络同步 | `getUpdatePacket` / `getUpdateTag`（项目已有模式），必要时自定义 `CustomPacketPayload` |
| `InteractionItemStack` 的渲染 | `BlockEntityRenderer` + `ItemRenderer.renderStatic`（项目已有多个 BER） |
| 世界内数量文字 | BER 内绘制或用 `Font` 渲染，或改为动作条提示 |
| 燃料 `StackHelper.isFuel` / burnTime | TFC `net.dries007.tfc.util.data.Fuel`（`FireboxBlockEntity` 已有用法） |
| 配方注册表 | 数据驱动 JSON 配方（项目已有 `ModRecipeTypes` / `ModRecipeSerializers`） |
| 物品耐久 `attemptDamageItem` | 1.21.1 的 `DataComponents.DAMAGE` / `hurtAndBreak` |
| 风箱 `IAirflowConsumerCapability` | TFC `IBellowsConsumer`（`LargeCruciblePartBlock` 已实现） |
| TOP/WAILA 进度条 | 项目没有 Jade/TOP，需要自选替代（见 5.4） |

### 5.2 命中盒的现实做法

1.21.1 里最稳的是**两格结构 + 顶层转发**，和 Pyrotech 一样：

- 底层方块：`SawmillBlock`，`useItemOn` 里根据 `hit.getDirection()` 和 `hit.getLocation()` 的局部坐标判断点的是"正面燃料区"还是"顶部槽位区"。
- 顶层方块：`SawmillTopBlock`，自身无模型，`useItemOn` / `useWithoutItem` 直接转发给下方方块实体。
- 若顶部悬浮区要超出方块 4 像素，可让顶层方块的 `getShape` 返回包含悬浮区的高度（例如 4/16 高），射线就会正常命中；不要试图把底层 shape 伸进上方方块的空间。

### 5.3 建议的类结构（不涉及具体代码）

```
content/sawmill/
├── SawmillBlock.java            底层：朝向、点亮状态、放置/破坏两格、交互分派
├── SawmillTopBlock.java         顶层：低碰撞、无渲染、交互转发
├── SawmillBlockEntity.java      槽位、燃料、状态机、配方、木屑、锯片耐久、能力
├── SawmillRecipe.java           输入 + 锯片档次 → 输出、耗时、木屑
├── SawmillRecipeSerializer.java JSON 序列化
├── SawmillBladeItem.java        锯片物品（耐久、tooltip）
├── SawmillSlots.java            （可选）槽位枚举与命中区域
└── client/SawmillRenderer.java  BER：锯片旋转、输入/输出物品、可选进度条
```

注册处：`ModBlocks`、`ModItems`、`ModBlockEntities`、`ModRecipeTypes`、`ModRecipeSerializers`、`ModCreativeTabs`。

### 5.4 无 GUI 的反馈方案（需要选型）

项目没有安装 Jade/TOP，不能照搬 Pyrotech 的"信息栏"。可选：

1. **纯物理反馈（最像 Pyrotech）**：锯片旋转 + 破坏粒子 + 音效 + 方块点亮；潜行看槽位时用动作条显示数量和进度百分比。
2. **浮空进度条**：BER 在机器上方画一条很细的进度条，靠近才显示。
3. **交互提示**：第一次右键时在动作条提示"顶部放原料 / 正面放燃料 / 空手取成品"。
4. **兼容 Jade**（如果以后加）：写一个 Jade provider。

建议 1 + 3 起步，2 作为后续增强。

### 5.5 与 TFC 现有玩法的重叠

TFC 1.21 已可以用锯子在合成栏手工切木头：

- 原木 → 8 个对应木材的 `lumber`
- 木板 → 4 个 `lumber`
- 台阶/楼梯 → 若干 `lumber`

所以"切割机切木头"会和手搓重叠。要让设备有意义，建议从以下方向选一个作为卖点：

- **自动化**：接漏斗/传送带后不用玩家站着搓。
- **更高产量**：同样的原木产出更多，或副产木屑（可做燃料/堆肥）。
- **处理手搓做不了的材料**：石头 → 台阶、砖、耐火砖等。
- **省工具耐久**：锯片比手工锯子耐用，且可以修复/更换。

### 5.6 移植风险

1. **两格方块的边角情况**：活塞推动、爆炸、结构方块、下半块被替换、存档加载时只有一半。项目里的 `ConvertingFurnace` 是现成参考，但要注意它没有 Pyrotech 那种"任一半被拆就整体消失"的完整处理。
2. **输入/输出槽阻塞规则**：Pyrotech 用"输出槽 0 有物品就不收新料"防止堆积；移植时要保留，否则自动化会无限塞料。
3. **命中区域与渲染位置必须一致**：物品看起来在台上、点击却点不到，是无 UI 机器最常见的手感问题。建议先做 `SHOW_INTERACTION_BOUNDS` 式的调试渲染（画框）再调坐标。
4. **客户端同步**：锯片、输入、输出、进度都要让客户端看见；项目已有 `getUpdatePacket` 模式，但要注意不要在每 tick 都发包。
5. **配方与锯片档次的数据模型**：Pyrotech 是"每个锯片档次注册一条配方"；1.21.1 的 JSON 配方更适合"一条配方 + 锯片档次字段 + 产量/时间表"，否则配方数量会翻几倍。需要先定。
6. **许可**：Pyrotech 代码是 Apache-2.0，可以参考和改写，但分发时要保留版权与许可声明；贴图/模型建议自制或确认来源，不要直接打包 Pyrotech 的美术资源。

---

## 6. 待确认的设计选择

1. 做一档（石制早期机）还是两档（石 + 砖/铁）？
2. 动力用**固体燃料持续燃烧**（Pyrotech 原样），还是 TFC 热量/机械动力？
3. 保留"锯片档次决定产出和速度"，还是简化成"一种锯片 + 耐久"？
4. 主打木头还是石材切割？（决定和 TFC 手搓锯子的重叠程度）
5. 要不要木屑副产物与木屑堆方块？
6. 无 GUI 的进度反馈选哪种（纯物理 / 浮空进度条 / 动作条提示）？
