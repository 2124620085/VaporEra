# Athenaeum 交互框架调查报告

> 调查日期：2026-11-25
> 调查对象：Athenaeum `1.12.2-1.19.6`（master 分支）
> 源码位置：`E:\下载处\参考源代码\_dl_athenaeum_20261125\athenaeum-1.12-master`
> 来源：`https://github.com/codetaylor/athenaeum-1.12`（通过 codeload 下载，Apache-2.0）
> 用途：为 Pyrotech 切割机（以及后续无 GUI 设备）移植到 1.21.1 提供框架级参考。
> 说明：本报告结论均来自源码阅读，未运行该模组；标注"注意"的是易踩的坑。

---

## 1. 结论摘要

Athenaeum 是 Pyrotech 作者自己写的通用前置库，版本 1.12.2-1.19.6，Apache-2.0。Pyrotech 的"无 GUI"体验几乎全部由其中的 **interaction 包** 提供，另外三个包（inventory、network.tile、module）支撑了机器的库存、客户端同步和模组结构。

核心设计可以概括成五点：

1. **交互盒是方块局部坐标的 AABB**，可以伸出方块之外；作者只按"朝北"写一份布局，框架旋转射线来适配四个朝向。
2. **命中不靠注册顺序，而按射线距离排序**；同一点可以同时命中多个交互，逐个尝试直到有一个消费点击。
3. **一个点击只做两件事**：空手取出，持物放入；潜行 + 滚轮才是"一次一个"。没有菜单、没有槽位 GUI。
4. **物品一直在世界里渲染**：实体渲染器分"实体层"和"叠加层"两遍，叠加层负责显示手持物品的预览和数量文字。
5. **同步按"脏数据"推送**：方块实体把可同步字段注册成 `ITileData`，服务端每 tick 只把变化的字段打包发给附近玩家。

移植到 1.21.1 时，**值得照搬的是概念和交互规则，不值得照搬的是 1.12 的实现细节**（Forge 事件、ThreadLocal 单例、以 TileEntity 为中心的网络服务在 1.21.1 都有更简单的替代）。

---

## 2. 代码结构

Athenaeum 共 201 个 Java 文件，主要包如下：

| 包 | 作用 | 与无 GUI 设备的关系 |
|---|---|---|
| `interaction` | 世界内交互：命中盒、点击、滚轮、渲染 | **核心** |
| `inventory` | 可观察/动态扩容的物品槽 | 机器槽位的基础 |
| `network.tile` | 方块实体字段的增量同步服务 | 无 UI 时客户端看到的状态全靠它 |
| `network` | 通用网络包服务（`IPacketService`） | 交互滚轮包、同步包都走这里 |
| `module` / `registry` | 模组模块化、自动注册 | Pyrotech 的模组骨架 |
| `gui` | 通用 GUI 容器与元素 | **Pyrotech 完全没用**（证明无 UI 是刻意选择） |
| `integration` | JEI / CraftTweaker / GameStages 适配 | 配方展示与权限限制 |
| `parser` / `packer` / `property` | 配方 JSON 解析、纹理图集打包、属性对象 | 构建期/资源处理工具 |
| `spi` / `tile` / `util` | 方块/物品/方块实体基类与工具 | 常用辅助 |

交互包文件清单（全部 19 个）：

```
api/InteractionBounds.java        预置交互盒：整块、半砖
api/InteractionRenderers.java     默认物品渲染、数量文字、GL 状态
api/Transform.java                平移/旋转/缩放描述
api/Quaternion.java               四元数
event/InteractionMouseScrollEventHandler.java   客户端滚轮捕获
network/CSPacketInteractionMouseWheel.java      滚轮包（客户端→服务端）
spi/IInteraction.java             交互接口
spi/InteractionBase.java          基础实现（面、盒）
spi/InteractionItemStack.java     物品槽交互（最常用）
spi/InteractionUseItemBase.java   用物品触发（打火石等）
spi/InteractionBucketBase.java    流体容器触发（水桶灭火）
spi/IInteractionItemStack.java    物品槽接口
spi/IInteractionItem.java         物品自身的交互钩子
spi/IInteractionRenderer.java     自定义渲染接口
spi/IBlockInteractable.java       方块侧入口
spi/ITileInteractable.java        方块实体侧入口
spi/TESRInteractable.java         通用实体渲染器
util/InteractionRayTracer.java    交互盒射线检测
util/InteractionRayTraceData.java 命中结果与排序
```

---

## 3. 交互框架：一次右键的完整流程

```
玩家右键
  │
  ├─ 客户端每帧：Block.collisionRayTrace()
  │     └─ interactionRayTrace()
  │           └─ InteractionRayTracer.collisionRayTrace()
  │                 ├─ 把射线平移到方块局部坐标
  │                 ├─ 按方块朝向旋转射线（作者只写朝北布局）
  │                 ├─ 射线两端各延长 2 格（防止起点在方块内）
  │                 ├─ 对每个启用的交互盒求交
  │                 └─ 按距离从近到远排序，塞进 RayTraceResult.hitInfo
  │
  ├─ 客户端点击 → Block.onBlockActivated()
  │     └─ IBlockInteractable.interact(MouseClick, ...)
  │           ├─ 冷却中 → 直接返回 false
  │           └─ ITileInteractable.interact(...)
  │                 ├─ 从玩家眼睛重新做一次 5 格射线
  │                 ├─ 确认命中的是本方块或"扩展交互"方块
  │                 ├─ 取出 hitInfo 里的命中列表（已按距离排序）
  │                 └─ 逐个调用 interaction.interact(...)，直到返回 true
  │
  ├─ 服务端收到原版右键包，重复同样的服务端流程（权威）
  │
  └─ 潜行 + 滚轮
        └─ InteractionMouseScrollEventHandler
              ├─ 只在潜行时拦截
              ├─ 取消原事件（防止切换快捷栏）
              └─ 发 CSPacketInteractionMouseWheel 到服务端
                    └─ 服务端按 delta 正负转成 MouseWheelUp / Down
```

### 3.1 命中检测（`InteractionRayTracer`）

关键实现（`interaction/util/InteractionRayTracer.java:36-96`）：

1. 把射线起点/终点减去方块坐标，变成局部坐标。
2. 根据 `tile.getTileFacing(...)` 绕方块中心 Y 轴旋转射线。**交互盒本身不旋转**，所以同一套"朝北"布局能自动适配四个朝向。
3. 射线两端各延长 2 格（`grow`），避免玩家贴脸时起点落在盒内导致漏检。
4. 对每个 `isEnabled()` 的交互盒调用 `AABB.calculateIntercept(...)`，并用 `allowInteractionWithSide(hitSide)` 过滤。
5. 用命中点到射线起点的距离平方排序，结果存进 `RayTraceResult.hitInfo`。

注意：

- **只支持水平四向**。`rotate()` 遇到 `UP` / `DOWN` 会直接抛异常（`InteractionRayTracer.java:126-129`）。所以无 UI 机器要么水平朝向，要么手工处理。
- **排序按距离，不按注册顺序**。想让某个交互优先，应该把它的盒子做得更靠近玩家，而不是调整数组顺序。
- 命中盒可以超出方块体积，这是"槽位悬空在机器上方"的基础。

### 3.2 服务端重新判定（`ITileInteractable.interact`）

真正执行时并不会直接使用客户端传来的命中盒，而是：

- 从玩家眼睛位置重新做一次 **5 格** 的方块射线（`ITileInteractable.java:113-115`）；
- 检查命中的方块位置是否等于方块实体的位置，或 `isExtendedInteraction(...)` 返回 true（`118-123`）；
- 遍历 `hitInfo` 里的命中列表，逐个校验手、面，再调用 `interact`（`127-138`）。

注意：

- 这 5 格是写死的，和玩家实际交互距离（创造/生存可能不同）不完全一致。
- **每次点击都会多做一次射线检测**，因此 `isExtendedInteraction` 的注释特别提醒"每帧都会调用，注意性能"。
- 扩展交互（两格高机器）就是靠这里放行"命中的位置不是本方块"的情况。

### 3.3 交互对象的接口

`IInteraction<T>`（`spi/IInteraction.java`）的核心成员：

| 成员 | 作用 |
|---|---|
| `EnumType { MouseClick, MouseWheelUp, MouseWheelDown }` | 三种输入来源 |
| `getInteractionBounds(world, pos, state)` | 返回方块局部坐标的 AABB |
| `allowInteractionWithHand(hand)` | 默认只允许主手 |
| `allowInteractionWithType(type)` | 默认三种都允许 |
| `allowInteractionWithSide(facing)` | 按面过滤 |
| `interact(...)` | 返回 true 表示消费这次点击 |
| `isEnabled()` | 每帧/每次命中都会调用，可用于动态开关 |
| `renderSolidPass` / `renderSolidPassText` / `renderAdditivePass` | 客户端三路渲染钩子 |
| `getTextOffset(...)` | 数量文字的偏移 |
| `forceRenderAdditivePassWhileSneaking()` | 潜行时是否仍渲染叠加层 |

`InteractionBase` 把允许的面编码成一个位掩码（`sides`），`allowInteractionWithSide` 只是位运算（`spi/InteractionBase.java:20-43`）。

### 3.4 物品槽交互的精确语义（已从源码确认）

`InteractionItemStack.interact`（`spi/InteractionItemStack.java:193-280`）：

| 输入 | 行为 | 数量 |
|---|---|---|
| 空手 + 鼠标点击 | 取出 | `Integer.MAX_VALUE`（整叠） |
| 空手 + 滚轮下 | 取出 | `1` |
| 持物 + 鼠标点击 | 放入 | 整叠（受槽位上限限制） |
| 持物 + 滚轮上 | 放入 | `1` |

细节：

- **滚轮只在潜行时才会发到服务端**（`event/InteractionMouseScrollEventHandler.java:41-44`），所以文档里写"潜行 + 滚轮"。
- 取出时，客户端用 `simulate = world.isRemote`，也就是客户端只模拟，真正修改在服务端（`265-272`、`362`）。
- 放入时会先检查 `isItemStackValid`（类型校验，不检查数量），再插入。
- **潜行 + 滚轮上有一个特殊行为**：如果当前槽里已经有物品，且手里的物品放不进去，框架会扫描玩家背包，把**同类的背包物品**拿来插入（`228-252`）。这是为了"槽里已有同类，手上拿的是别的东西"这种场景。
- 点击取出的成功音效只对 `MouseClick` 播放，滚轮取出不响（`onExtract`，`325-340`）。
- `getInsertionIndex` 允许把物品路由到不同槽位处理器（例如"有效原料进输入槽，无效物品直接进输出槽"），默认是 0（`398-401`）。

注意：

- `isItemStackValid` 在客户端每帧都会被渲染路径调用（判断是否显示手持物品预览），源码明确要求"必须快"（`IInteractionItemStack.java:24-30`）。做移植时，如果把配方查询放进去，需要缓存。
- 客户端也会执行一遍 `interact`（用于预测/音效），但所有修改都是 `simulate`。不要在 `interact` 里写只在客户端产生副作用的逻辑。

### 3.5 其他交互基类

- `InteractionUseItemBase`：只响应 `MouseClick`，通过 `IInteractionItem` 转交给物品自己处理，并在成功后自动扣物品耐久（`spi/InteractionUseItemBase.java:22-64`）。Pyrotech 的打火石/火焰弹就是它的子类。
- `InteractionBucketBase`：只要玩家手持任何带流体能力的物品就允许交互，然后走 `FluidUtilFix.interactWithFluidHandler`（`spi/InteractionBucketBase.java:39-47`）。Pyrotech 的"水桶灭火"基于它。

### 3.6 交互冷却

- `IBlockInteractable.interact` 在 `tile.getInteractionCooldown() > 0` 时直接返回 false（`spi/IBlockInteractable.java:34-37`）。
- Pyrotech 切割机在点燃后设置 5 tick 冷却，避免玩家点燃的同一瞬间又把东西放进/取出（`TileCombustionWorkerStoneBase.workerSetActive`）。
- 这个冷却**不会阻止客户端渲染**，只阻止执行。

### 3.7 权限与阶段

- `ITileInteractable.allowInteractionWithPlayer` 会在装了 GameStages 时检查阶段（`spi/ITileInteractable.java:75-88`）。
- 不装 GameStages 时恒为 true。移植时如果不需要阶段限制，可以整段去掉。

---

## 4. 渲染：无 GUI 的"看得见"

`TESRInteractable` 是一个通用的 `TileEntitySpecialRenderer`，所有可交互方块共用一个渲染器（`spi/TESRInteractable.java`）。

### 4.1 两遍渲染

- `MinecraftForgeClient.getRenderPass() == 0`：**实体层**，渲染真实存在的物品（槽里的东西）。
- `== 1`：**叠加层**，只在允许交互时渲染：
  - 空槽 + 手持有效物品 → 渲染一个半透明的"预览物品"，告诉玩家会放成什么样；
  - 非空槽 + 空手或潜行 → 再画一遍槽内物品（高亮效果）。

`setupAdditiveGLState` 把颜色 alpha 设为 0.2 并使用加法混合（`api/InteractionRenderers.java:155-163`）。

### 4.2 数量文字

- 只有玩家**潜行**，或配置 `ALWAYS_SHOW_QUANTITIES = true` 时才显示（`spi/TESRInteractable.java:82-96`）。
- 文字内容是 `stack.getCount()`，`<= 1` 不画（`api/InteractionRenderers.java:186-189`）。
- 文字永远面向玩家（用 `playerViewY/X` 抵消视角），带半透明黑底，关闭深度测试，所以不会被方块挡住。

### 4.3 调试

- `ModAthenaeumConfig.INTERACTION_CLIENT.SHOW_INTERACTION_BOUNDS` 为 true 时，会把命中的交互盒用绿线画出来（`spi/TESRInteractable.java:155-191`）。
- `ALWAYS_SHOW_QUANTITIES` 让数量文字常显。
- 这两个开关对移植调试非常有用，建议在新框架里保留等价物。

### 4.4 Transform

- `Transform` 只是平移 + 四元数旋转 + 缩放的组合（`api/Transform.java`）。
- 槽位布局由作者在构造交互时写死；需要动画时，重写 `getTransform(...)` 按时间返回不同值（Pyrotech 锯片就是重写渲染器，按世界时间叠加旋转）。
- 坐标系是方块局部坐标，和交互盒同一个空间。

---

## 5. 网络同步：`network.tile` 包

无 UI 设备没有 Container 菜单，客户端要显示槽位、进度、燃烧状态，全靠这套增量同步。

### 5.1 数据单元：`ITileData`

每个可同步字段实现 `ITileData`（`network/tile/spi/ITileData.java`）：

- `isDirty / setDirty / forceUpdate`
- `update()`：服务端每 tick 调用
- `read(PacketBuffer)` / `write(PacketBuffer)`

现成实现有：Boolean、Integer、Float、String、Enum、ItemStack、ItemStackHandler、LargeItemStackHandler、FluidTank、EnergyStorage。

### 5.2 注册与推送

- 方块实体在构造时调用 `registerTileDataForNetwork(ITileData[])`（`network/tile/spi/TileEntityDataBase.java:35-38`）。
- `TileDataService` 为每个方块实体建一个 `TileDataTracker`（`TileDataService.java:46-59`）。
- 服务端每 tick 遍历所有 tracker：
  - 跳过已失效或世界为 null 的方块实体；
  - 让每个数据 `update()`；
  - 只把 dirty 的字段按"索引 + 负载"写进一个包；
  - 通过 `sendToDimension` 发给该维度所有玩家（`TileDataService.java:63-138`）。
- 客户端收到包后，按索引写入对应字段，然后调用方块实体的 `onTileDataUpdate()`（`TileDataTracker.java:93-115`）。

注意：

- **一个方块实体的所有字段共用一个包**，且只在有变化时发，所以空闲机器几乎不产生流量。
- `TileDataBase` 支持 `updateInterval`（例如每 20 tick 才允许同步一次），用于进度这种高频但不需要每 tick 精确的值（`network/tile/spi/TileDataBase.java:41-50`）。
- `forceUpdate()` 可以无视 dirty 标记强制发一次（例如燃料变化后强制刷新燃烧时间）。
- 这套服务和 `TileEntity.getUpdateTag()` 是并行的：`getUpdateTag` 负责"区块加载时的完整状态"，`TileDataService` 负责"运行中的增量变化"。

### 5.3 调试工具

- `TileDataServiceClientMonitor` / `TileDataTrackerUpdateMonitor` / `TileDataServiceOverlayRenderer`：在客户端屏幕上显示每个方块实体发了多少包、哪些字段在更新（默认关闭，配置在 `ModAthenaeumConfig.TILE_DATA_SERVICE`）。
- 对调试"客户端看到的槽位/进度不对"非常有用。

---

## 6. 库存层：`inventory` 包

| 类 | 特点 | Pyrotech 里的用途 |
|---|---|---|
| `ObservableStackHandler` | `ItemStackHandler` + 内容变化观察者 | 几乎所有槽位 |
| `DynamicStackHandler` | 槽位数组可自动扩容；额外的 `insertItem(stack, simulate)` 依次填满 | 输出缓冲 |
| `LargeDynamicStackHandler` | 同上，NBT 用 int 存数量（突破 127 限制） | 切割机输出（9 槽） |
| `LargeItemStackHandler` | 固定大小，数量用 int | 大容量存储 |
| `LIFOStackHandler` | 始终插到第一个空位、始终从最后一个非空位取 | 营火燃料等"后进先出"容器 |
| `PredicateSlotItemHandler` | 带过滤的槽 | 通用 |

注意：

- `DynamicStackHandler` 的槽位数组会**无限增长**（`insertItem` 里 `while` 扩容），所以调用方必须自己限制容量，否则内存会一直涨。Pyrotech 用"输出槽 0 有物品就拒绝新输入"来间接限制。
- `ObservableStackHandler` 的观察者是在 `onContentsChanged` 里同步调用的，不要在观察者里做重活。

---

## 7. 其余部分

- **module / registry**：`ModuleBase` + `ModuleManager` + `ModuleRegistry` 把模组拆成模块，每个模块自动注册方块/物品/配方/网络包，并路由 FML 生命周期事件。Pyrotech 的 `ModuleTechMachine` 等就是这个体系的产物。1.21.1 用 `DeferredRegister` 更简单，不需要照搬。
- **network**：`IPacketService` 封装了发送到全部/附近/维度/单个玩家等操作，底层是 Forge 的 `ThreadedNetworkWrapper`。移植时换成 `CustomPacketPayload` + `PacketDistributor`。
- **gui**：提供 `ContainerBase` / `GuiContainerBase` / 各种 `GuiElement`（液体槽、纹理按钮等）。**Pyrotech 一个都没用**，说明"无 UI"是作者主动选择，而不是因为库不支持。
- **integration**：JEI（配方分类/包装器）、CraftTweaker（ZenScript 接口）、GameStages（阶段限制）。
- **parser**：把 JSON 里的物品/配方字符串解析成 `Ingredient`，支持矿物词典。
- **packer**：构建期纹理图集打包（把多个小图拼成一张，减少贴图切换）。
- **util**：`StackHelper`（燃料判断、燃烧时间、掉落、放入背包）、`BlockHelper`、`RenderHelper`、`ParticleHelper`、`SoundHelper`、`FacingHelper`、`AABBHelper`、`RecipeHelper` 等。

---

## 8. 对 vaporeora 移植的启示

### 8.1 值得照搬的概念

1. **交互盒独立于碰撞盒**：玩家看不到，但射线能命中。这是"槽位悬空"的前提。
2. **只写一份朝北布局，靠旋转射线适配四向**：减少四倍工作量，也避免四套坐标写错。
3. **按距离排序，而不是按注册顺序**：布局天然决定优先级。
4. **点击/滚轮分工**：点击整叠，潜行 + 滚轮逐个，右键空手取出。规则简单、可教学。
5. **实体层 + 叠加层两遍渲染**：预览物品、高亮槽位、数量文字都放在叠加层。
6. **客户端只做预测**：所有修改以服务端为准；客户端用 simulate。
7. **增量同步**：只发变化字段，空闲机器零流量。
8. **调试开关**：画交互盒、常显数量。做新机器时能省大量调坐标时间。

### 8.2 1.21.1 的映射建议

| Athenaeum 1.12 | 1.21.1 建议 |
|---|---|
| `IBlockInteractable` + `onBlockActivated` | `BlockBehaviour#useItemOn` / `useWithoutItem` |
| `collisionRayTrace` + 自定义 hitInfo | 顶层 marker 方块转发 + `BlockHitResult.getLocation()` 局部坐标分派；或 `getShape` 扩大命中区 |
| `IInteraction` 数组 | 自写 `InteractionSlot` 列表（面、AABB、校验、执行） |
| `MouseWheel` 事件 + 自定义包 | NeoForge `InputEvent.MouseScrollingEvent` + `CustomPacketPayload`（仅潜行时拦截） |
| `TESRInteractable` 双 pass | `BlockEntityRenderer` 正常渲染 + 额外渲染手持预览；数量文字用 `Font` |
| `Transform`（四元数） | `PoseStack.translate/mulPose/scale` |
| `TileDataService` | `getUpdatePacket` / `getUpdateTag` + 按需 `CustomPacketPayload` |
| `ObservableStackHandler` | NeoForge `ItemStackHandler` + `onContentsChanged` |
| `getInteractionCooldown` | 方块实体里一个 tick 计数器 |
| `SHOW_INTERACTION_BOUNDS` | 自写调试渲染（`RenderLevelStageEvent` 或 BER 内画线） |

### 8.3 1.21.1 上需要特别注意的差异

1. **方块形状不能无限外扩**：`getShape` 返回的形状一旦进入上方方块的空间，会被上方方块挡住。两格结构仍然是最稳的方案。
2. **没有现成的"多交互命中列表"**：原版一次射线只返回一个方块和一个命中点。需要在 `useItemOn` 里自己根据命中点判断是哪个槽位（推荐），或者像 Athenaeum 那样在客户端做多盒求交再发包（复杂，不建议）。
3. **滚轮事件在 NeoForge 里仍可用**，但要注意不要影响快捷栏切换；Athenaeum 的做法是只在潜行且看向有效交互时取消事件。
4. **客户端预测要谨慎**：1.21.1 的方块交互默认就有客户端/服务端双执行，容易重复扣物品；建议所有修改只在 `!level.isClientSide` 执行，客户端只做视觉反馈。
5. **渲染性能**：BER 每帧都会跑，不要把配方查询、复杂 AABB 计算放进去；Athenaeum 的 `isItemStackValid` 注释也是这个意思。

### 8.4 一个最小可行框架（建议）

```
interaction/
├── InteractionSlot.java       面 + AABB + 校验 + 放入/取出 + 名字
├── SlotHost.java              getSlots()、按命中点找槽、冷却
├── SlotHit.java               命中结果（槽 + 命中点）
└── client/
    ├── SlotRenderer.java      统一渲染槽内物品/预览/数量
    └── SlotDebugRenderer.java 画交互盒（调试）
```

`SawmillBlockEntity` 实现 `SlotHost`，`SawmillBlock` 在 `useItemOn` 里：

1. 把命中点换算成方块局部坐标；
2. 遍历槽位找第一个命中且允许的槽；
3. 空手 → 取出；持物 → 放入；
4. 潜行 + 滚轮由客户端发包，服务端再走同一套槽位逻辑。

这样既保留了 Athenaeum 的手感，又完全基于 1.21.1 原生 API。

---

## 9. 已知局限

- 本报告只读了源码，没有实际运行 Athenaeum 或 Pyrotech；交互手感（例如滚轮的方向、5 格距离是否够）建议在游戏里验证。
- 下载的是 master 分支（1.19.6），Pyrotech 的 `project.gradle` 要求 `[1.12.2-1.19.5,)`。核心交互逻辑在 1.19.5→1.19.6 之间未见明显改动，但不能排除细节差异。
- 1.12 的 Forge API 与 1.21.1 差异很大，本报告只提炼设计，不建议逐行翻译。

---

## 10. 关键文件索引

相对 `athenaeum-1.12-master/src/main/java/com/codetaylor/mc/athenaeum/`：

| 关注点 | 文件 |
|---|---|
| 交互接口 | `interaction/spi/IInteraction.java` |
| 物品槽交互（放入/取出规则） | `interaction/spi/InteractionItemStack.java` |
| 方块侧入口 / 冷却 | `interaction/spi/IBlockInteractable.java` |
| 方块实体侧入口 / 扩展交互 / 重射线 | `interaction/spi/ITileInteractable.java` |
| 命中检测与排序 | `interaction/util/InteractionRayTracer.java` |
| 滚轮捕获 | `interaction/event/InteractionMouseScrollEventHandler.java` |
| 滚轮包 | `interaction/network/CSPacketInteractionMouseWheel.java` |
| 通用渲染器（双 pass、数量文字、调试框） | `interaction/spi/TESRInteractable.java` |
| 默认物品渲染与 GL | `interaction/api/InteractionRenderers.java` |
| 布局变换 | `interaction/api/Transform.java` |
| 方块实体增量同步 | `network/tile/TileDataService.java`、`TileDataTracker.java` |
| 可观察槽位 | `inventory/ObservableStackHandler.java` |
| 动态扩容槽位 | `inventory/DynamicStackHandler.java`、`LargeDynamicStackHandler.java` |
| 调试配置 | `ModAthenaeumConfig.java` |
