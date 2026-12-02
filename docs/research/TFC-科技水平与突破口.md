# VaporEra 技术规格书

## TFC 1.21.x 科技水平评估与「手工业 → 蒸汽自动化」突破口

> **文档用途**：本文档是 VaporEra 新项目重建、科技树设计、首版开发与验收的唯一依据。可以直接照着第 5 章重建工程，照着第 4 章做内容。
>
> **调查对象**：TerraFirmaCraft 1.21.x（Minecraft 1.21.1 / NeoForge 21.1.234）
> **调查日期**：2026-10-18
> **源码位置**：`C:\Users\轩洛luo\AppData\Roaming\JetBrains\IdeaIC2025.2\scratches\TFC\TerraFirmaCraft-1.21.x`
> **许可证**：TFC 使用 EUPL 1.2（`LICENSE.txt`、`README.md`）

**标记说明**

- 【已核实】= 已直接对照 TFC 源码确认
- 【设计决策】= 本文档为 VaporEra 定下的方案，开发时按此执行
- 【待确认】= 实现前需要用实际版本/实际文件确认的事项

---

## 目录

1. 项目定义
2. TFC 科技水平总评
3. 四条科技线详解
4. 结构性瓶颈：为什么 TFC 卡在手工业
5. VaporEra 突破口与科技树设计
6. 新项目技术规格（可直接照建）
7. 实施路线与里程碑
8. 风险与未决问题
9. 附录

---

# 1. 项目定义

## 1.1 一句话

**VaporEra 是 TFC 1.21.1 的 NeoForge 附属模组，把 TFC 的「水车/风车 + 手工工坊」推进到「畜力 → 机床 → 蒸汽动力」的工业化阶段。**

## 1.2 平台与版本

| 项目 | 版本 | 说明 |
|---|---|---|
| Minecraft | 1.21.1 | 与 TFC 1.21.x 一致 |
| 模组加载器 | NeoForge 21.1.234 | 与 TFC 当前源码一致 |
| Java | 21 | 必须 |
| 构建插件 | ModDevGradle 2.0.107 | 与 TFC 一致 |
| Gradle | 8.8 | 与 TFC 一致 |
| 前置模组 | TerraFirmaCraft（NeoForge 版）、Patchouli | TFC 的必需前置 |

> **重要**：Forge 与 NeoForge 从 1.20.1 之后已经分叉，不存在官方「一键升级」。现有 VaporEra 是 Forge MDK 模板，且没有任何真实功能代码，因此**重建 NeoForge 工程是最省事、最干净的方案**，不是重写项目。

## 1.3 设计支柱

1. **TFC 味优先**：保留生存压力、季节、食物腐烂、重量、热量、燃料等核心循环。
2. **动力不免费**：蒸汽机要烧燃料和水，机器要维护；自动化省的是人力，不是资源。
3. **机器造机器**：用机床与标准件形成自举循环，这是「手工业 → 工业化」的真正分界。
4. **玩家建工厂**：提供可组合的机器与物流，而不是一个万能方块。
5. **尽量不改 TFC 核心**：优先用公开 API；Mixins 只作为最后手段，并且配置可关。
6. **数据驱动**：机器配方尽量用 JSON，方便平衡和扩展。

## 1.4 非目标（首版不做）

- 电力、内燃机、计算机。
- 完整的流体/热力学仿真。
- 推翻 TFC 的旋转网络；首版只做「接入 + 扩展」。
- 自动采矿、自动战斗、魔法传送。
- 多人服务器经济系统。

## 1.5 成功标准

首版（M3）完成时，玩家应该能：

1. 在没有河流和风口的地方，用畜力驱动磨盘/动力锤。
2. 用一条自动物流线把原料送进机器、把产物取出来。
3. 用水力机床造出第一台蒸汽机的全部零件。
4. 用蒸汽机驱动一个脱离河流的工坊。
5. 用蒸汽锤自动完成需要 draw/bend/punch 的工具头锻造。
6. 全程仍然需要关注燃料、水、磨损和动物饲料。

---

# 2. TFC 科技水平总评

## 2.1 一句话结论

> **材料科技到了 18 世纪，动力科技停在 13 世纪，物流和操作还是手工时代。**

TFC 已经拥有高炉、坩埚钢、动力织机、水车/风车、传动轴和齿轮箱，但这些先进要素没有连成体系：

- 机器不能自己供料；
- 动力不能并网、不能储能；
- 动力源被河流/风口锁死；
- 机器不能造机器。

所以它是「点状机械化」，不是「工业化」。

## 2.2 六分制评级

| 等级 | 含义 |
|---|---|
| 0 | 纯手工 |
| 1 | 畜力 |
| 2 | 水力 |
| 3 | 风力 |
| 4 | 蒸汽 |
| 5 | 电力 |
| 6 | 全自动化 |

| 领域 | 评级 | 依据 |
|---|---|---|
| 冶金材料 | **4.5** | 高炉、坩埚钢、焊接、蓝/红钢；材料端接近 18 世纪 |
| 冶金工艺 | **2.5** | 关键步骤仍靠玩家砧上操作；动力锤只能轻击 |
| 种植 | **1.5** | 有轮作/养分/季节模型，但无机械 |
| 畜牧 | **1.0** | 纯手工，无畜力机械 |
| 机械动力 | **2.5–3.0** | 有水车/风车和传动网络，但单源、同速、无负载、无储能 |
| **综合** | **≈2.5** | 材料超前、动力与物流滞后 |

---

# 3. 四条科技线详解

## 3.1 冶金线

### 3.1.1 完整链条

| 阶段 | 设备/操作 | 关键类与位置 | 备注 |
|---|---|---|---|
| 探矿 | 地质锤右键扫描 | `common/items/PropickItem.java:105` | 地表小矿可直接捡 |
| 淘洗 | 淘金盘水中长按 120 tick | `PanItem.java:52,80` | 无选矿/富集 |
| 溜槽 | 流动水 + 矿砂 | `SluiceBlockEntity.java:45` | 产物落地，无库存 |
| 木炭 | 原木堆 → 燃烧 → 炭堆 | `BurningLogPileBlockEntity.java:66` | 木炭 1350°C |
| 烧陶 | 坑窑 | `PitKilnBlockEntity.java:229` | — |
| 熔炼 | 火坑 / 坩埚 | `AbstractFirepitBlockEntity.java:68`；`CrucibleBlockEntity.java:65` | 坩埚无燃料，外部供热 |
| 块炼铁 | 块炼炉 14400 tick（12 分钟） | `BloomeryBlockEntity.java:46` | 破块取 bloom |
| 高炉 | 生铁 | `BlastFurnaceBlockEntity.java:60` | 燃料/原料从烟囱丢入 |
| 锻造 | 砧 | `AnvilBlockEntity.java:244,344,439` | GUI 计划 + 8 个锻造按钮 |
| 模具 | 模具台 | `MoldTableBlockEntity.java:56` | 坩埚→模具台走 channel |

### 3.1.2 温度与燃料【已核实】

- 木炭基础温度 1350°C；煤 1415°C。
- 风箱每次推入 200 air，最多给设备 +600°C，且不超过基础温度的 50%。
- 最高约 1950°C，刚好跨过铸铁 1535°C / 钢 1540°C。
- 熟铁/钢的可锻温度约 921/924°C；焊接约 1228/1232°C。
- 高炉燃料只接受木炭（`tags/item/blast_furnace_fuel.json`）。

### 3.1.3 材料层级

1. **青铜**：铜 88–92% + 锡 8–12%；另有铋青铜、黑青铜。
2. **熟铁**：raw bloom → 砧 tier2 两次精炼。
3. **钢**：高炉生铁 → 砧 3 次击打 → 高碳钢 → 砧 → 钢。
4. **黑钢**：弱钢（钢 50–70% / 镍 15–25% / 黑青铜 15–25%）+ 生铁焊接 → 高碳黑钢 → 砧 → 黑钢。
5. **蓝钢/红钢**：黑钢 + 钢 + 铋青铜/银金，同构升级。
6. **砧等级**：石 0 / 铜 1 / 青铜 2 / 熟铁 3 / 钢 4 / 黑钢 5 / 蓝红钢 6。
7. **天花板**：蓝钢/红钢。

### 3.1.4 必须玩家亲手做的环节

| 环节 | 交互 | 自动化现状 |
|---|---|---|
| 探矿 | 右键扫描 | 无 |
| 装盘/淘洗 | 水中长按 | 无 |
| 点火 | 火石长按 72 tick | 发射器可点火 |
| 风箱 | 右键 | **曲轴可自动驱动** |
| 砧上锻造 | GUI 选计划 + 8 按钮 | 动力锤只能 HIT_LIGHT |
| 焊接 | 砧 GUI | 无 |
| 高炉投料 | 烟囱丢物品实体 | 无 |
| 块炼炉开关/破块 | 右键/破块 | 无 |
| 坩埚 9 槽/取件 | GUI | 有物品能力但流程手动 |
| 手摇磨盘 | 长按 90 tick/个 | **旋转网络可自动** |

### 3.1.5 已核实的关键接口

- **砧**：注册了 `ITEM` 能力（`BlockCapabilities.java`），但只是把 4 个 GUI 槽（主/副/锤/助熔剂）原样暴露，没有按面/按流程的自动上料；锻造仍需玩家或动力锤。
- **高炉**：注册了 `ITEM` 能力，但侧面只允许插入 tuyere（`BlastFurnaceBlockEntity.java:244`），燃料仍靠烟囱物品实体。
- **动力锤、溜槽、泵**：没有物品/流体能力注册，是自动化流水线最明显的断点。
- **自动化锁**：曲轴轴杆和动力锤都需要钢（`CrankshaftBlock.java:54,70`），所以整套自动化锁在首次出钢之后。

### 3.1.6 冶金线结论

**材料端足够造蒸汽机，工艺端却停在手工工坊。** 突破口不是继续加材料，而是：

1. 把炉/砧/锤的物流接通；
2. 让动力锤能执行任意锻造步骤（draw/bend/punch）；
3. 用「机床 + 标准件」把机器制造本身自动化。

## 3.2 种植线

### 3.2.1 作物系统

- 29 种作物 + 8 种果树（`Crop.java:30-76`、`FruitBlocks.java:147-156`）。
- 每 2 游戏日结算一次生长（`CropHelpers.java:41-49`）。
- 基础满生长约 24 游戏日（`GROWTH_FACTOR = 1/(24*日历日)`）。
- 光照要求亮度 ≥12，否则生长上限为 0（`CropHelpers.java:51-54`）。
- 温湿度由 `ClimateRange` 控制：严格满足才「生长」，放宽只「存活」，否则死亡。
- 温度随月份/季节插值（`OverworldClimateModel.java:130-140`）。
- 湿度 = 降雨（0–60）+ 4 格内水源（+40），再乘土壤系数 0.5–2（`FarmlandBlock.java:121-236`）。
- 水稻需要淹水（`FloodedCropBlock.java:85-88`）。

### 3.2.2 养分与肥料

- 农田 BE 存 N/P/K 各 0–1（`FarmlandBlockEntity.java:37,133-171`）。
- 生长按作物系数消耗；豆类/覆盖作物为负系数，反向补肥，形成事实上的轮作（无专门轮作代码）。
- 肥料数据驱动（`data/tfc/fertilizer/*.json`）。
- 施肥入口需要玩家右键（`CropHelpers.java:234-280`）。
- 堆肥：16 绿 + 16 棕，投料只能右键（`ComposterBlockEntity.java:133-210`）。

### 3.2.3 水与灌溉

- 渡槽是 logged 流体方块，水平传播，不产生新水源、不外溢（`AqueductBlock.java:54,93-97,248-336`）。
- 钢泵必须由相邻曲轴驱动，16 格管道、最多灌 32 格（`PumpBlockEntity.java:34-68,70-71`）。
- **关键断点**：泵输出若为渡槽，直接 `return`，不能向渡槽供水（`PumpBlockEntity.java:46-49`）。
- `additionalWater` 字段只写不读（`IFarmland.java:130-134`），是未完成机制。
- 水车只认河流水，静水会阻碍（`WaterWheelBlockEntity.java:104-140`）。

### 3.2.4 收获与加工

- 收割 = 左键破坏；只有最终 age 掉落产物，数量由 `CropBlockEntity.yield` 插值。
- 镰刀只提供 3×3 手动范围收割（`ScytheItem.java:41-58`）。
- 可采摘作物右键取果并回退生长（`PickableCropBlock.java:77-104`）。
- 南瓜/西瓜蔓延（`SpreadingCropBlock.java:68-91`）。
- 磨粉：手推 90 tick/个，或旋转网络自动循环；侧向输入/下方输出可漏斗（`QuernBlockEntity.java:41-104,147-152`）。
- 腐烂按玩家 tick 计，基准 22 天 × 系数（`FoodCapability.java:361-394`）。

### 3.2.5 种植线结论

模型是全模组最精细的，但操作是最原始的：

- 可直接自动化的只有磨盘（旋转 + 漏斗）和堆肥桶下方抽取；
- 播种、施肥、收割、堆肥投料、浇水全部依赖玩家右键；
- 农田/作物没有对外物品能力。

## 3.3 畜牧线

### 3.3.1 动物与产物

| 动物 | 产物 | 关键参数 |
|---|---|---|
| 猪 | 肉/皮 | 1–10 仔，妊娠 19 天，成年 80 天 |
| 牛/山羊/牦牛 | 奶 + 肉/皮 | 产奶间隔 24/72/24 小时 |
| 绵羊/羊驼/麝牛 | 毛 + 肉/皮 | 产毛间隔 168/120/96 小时 |
| 鸡/鸭/鹌鹑 | 蛋 + 羽毛 | 8 天孵化，产蛋 30/32/28 小时 |
| 马/驴/骡 | 骑乘/驮运 | 马×驴=骡，骡不育 |

### 3.3.2 驯化、繁殖、基因

- familiarity 0–1：野生成体上限 0.35；幼崽继承母值；喂食 +0.06；低于 0.3 每天衰减 0.02（`TFCAnimalProperties.java:95-111,298-303`）。
- 交配条件：成年、familiarity ≥0.3、未孕、不饿、冷却 1 天（`TFCAnimalProperties.java:255-262`）。
- 雄性 `BreedBehavior` 每 200 tick 找附近异性（`BreedBehavior.java:39-47,107-112`）。
- 妊娠记录父母基因，到期产 1–childCount 仔；雌 +10 uses、雄 +5 uses。
- 基因很浅：后代体型 = 父母均值 ±3，1/20 为 runt；马遗传生命/跳跃/速度/花色；**无近亲、无谱系、无遗传病**。
- 年龄：成年后按 uses 计数进入 OLD，停产只能屠宰，是「工作寿命」而非自然衰老。

### 3.3.3 饲养与采集

- 手持食物右键喂食；`isHungry` = 距上次喂食 >1 天。
- 没有饲料槽、自动喂食、放牧或专用畜栏方块；只能用原版栅栏。
- 产奶/剪毛/产蛋只查 familiarity，不查饥饿；只有繁殖要求不饿。
- 奶：玩家手持带 `IFluidHandlerItem` 的容器，每次 1 桶（`DairyAnimal.java:42-77`）。
- 毛：玩家剪；familiarity >0.99 得 2 毛（`WoolyAnimal.java:44-67`）。
- 蛋：只有巢箱中的坐巢鸟会产蛋；巢箱下方可抽蛋（`NestBoxBlockEntity.java:35-99`）。
- 羽毛：潜行空手右键拔，扣 15% 血（`Pluckable.java:35-87`）。
- 屠宰：玩家击杀；被掠食者杀死会失去皮/骨。

### 3.3.4 畜牧线结论

- 纯手工畜牧；
- 唯一原生自动化是「巢箱 + 漏斗收蛋」，但漏斗需要钢板，属钢铁时代；
- **没有畜力机械**——这是「畜牧 → 工业」最自然的接口。

## 3.4 机械动力线

### 3.4.1 系统本质

TFC 的旋转系统是**转速网络**，不是功率网络：

- `Rotation` 只有 angle / speed / direction，没有 torque、load、能量存储（`Rotation.java:23`）。
- `RotationNetwork.java:89-90` 明确「不比较速度，速度应恒定以避免破坏」。
- 每个网络只允许一个源；`RotationNetworkManager.addSource` 若相邻已有网络直接失败（`RotationNetworkManager.java:69-105`）。
- 网络拓扑不存 NBT，区块加载时由各 BE 的 `onLoadAdditional()` 重建。

### 3.4.2 动力源（全部）

| 源 | 转速 | 限制 | 实现 |
|---|---|---|---|
| 水车 | 15 RPM | 只识别 `RIVER_WATER`（`:123`），每 40 tick 重算 5×5 流场 | `WaterWheelBlockEntity.java:190` 匿名 `SourceNode` |
| 风车 | 15 RPM | 需 13×13×1 净空；海平面 -6 以下无风；风速随昼夜/天气变化 | `WindmillBlockEntity.java:139` 匿名 `SourceNode` |
| 创造马达 | 30 RPM | 仅测试用 | `CreativeRotationBlockEntity.java:127` `CreativeSourceNode` |

### 3.4.3 传播规则

- 节点连接是 `EnumSet<Direction>`，双向确认、handedness 必须一致。
- BFS 扩散 + 回访防环（`RotationNetwork.java:49-188`）。
- 轴连续 5 段上限，超过则节点失效并计划破坏（`AxleNode.java:21,43-48`）。
- 齿轮箱只换向/换手性，最多启用两个轴，不调速（`GearBoxBlockEntity.java:57-72`）。
- 离合器被红石充能即断开（`ClutchBlockEntity.java:50-57`），这是唯一的红石控制。
- 管理器本身不 tick，靠各源 BE 的 `Rotation.Tickable` 推进角度。

### 3.4.4 机械加工设备

| 设备 | 输入/输出 | 限制 |
|---|---|---|
| 磨盘 Quern | 物品 → 粉末 | 手动 90 tick/次；联网按 `speed*90/2π` 推进，15 RPM 约 80 tick/次；消耗手磨石耐久；可漏斗 |
| 动力织机 Power Loom | 物品 → 成品 | 每 π/2 弧度推一次；15 RPM 约 20 tick/步；仅侧面轴输入；可漏斗 |
| 曲轴 Crankshaft | 旋转 → 往复 | 单连接 Sink；本身不加工 |
| 动力锤 Trip Hammer | 锤 + 前方砧 | 必须上方 Bladed Axle；只在角度跨越 180° 触发 HIT_LIGHT；消耗锤耐久；无物品 IO |
| 风箱 Bellows | 曲轴 → 脉冲空气 | 每推 200 air；给设备增温，同时加快燃料消耗；无曲轴时手动 |
| 泵 Pump | 曲轴 → 流体 | 16 格管道、32 格灌注；不能灌渡槽；只认水类流体 |
| 溜槽 Sluice | 流动水 + 矿砂 → 矿石 | 默认 100 tick/个；无旋转、无漏斗，靠世界掉落物 |

### 3.4.5 公开 API 可见性【已核实】

| 类/方法 | 可见性 | 外部模组能用吗 |
|---|---|---|
| `Node`（`network()`、`rotation()`、`connections()`、`pos()`） | public | ✅ 可读网络 id 与当前旋转 |
| `SourceNode` / `SinkNode` / `Rotation.Tickable` | public | ✅ 可继承、可调速 |
| `RotationNetworkManager.get(Level)` / `performAction` / `addSource` | public | ✅ 可接入网络 |
| `NetworkAction` | public | ✅ |
| `RotatingBlockEntity` / `RotationSinkBlockEntity` | public | ✅ 可实现 |
| `RotationNetwork` / `RotationAccess` / `NetworkAddAction` | 包私有 | ❌ 不能枚举网络内所有节点 |
| `TFCBlockEntities.register` | private | ❌ 外部需自建 `DeferredRegister` |
| NeoForge capability | 无 | ❌ 旋转网络不是 capability，只能编译依赖 TFC |

**重要结论**：外部模组可以**读取自己的节点属于哪个网络、当前速度是多少**，但**不能枚举同一网络里的所有节点**。这决定了功率/负载模型的设计方式（见 5.7）。

### 3.4.6 已有能力注册（`BlockCapabilities.java`）

- 已注册 ITEM：Anvil、Barrel、Blast Furnace、Bowl、Charcoal Forge、Composter、Crate、Crucible、Firebox、Firepit、Grill、Large Vessel、Loom、Power Loom、Nest Box、Pot、Powderkeg、Quern、Chest、Trapped Chest、Mold Table。
- 已注册 FLUID：Barrel、Blast Furnace、Crucible、Lamp、Pot、Mold Table。
- **未注册**：Trip Hammer、Sluice、Pump、Farmland、Crop。

### 3.4.7 机械动力线结论

TFC 有稳固的「水/风 → 轴 → 齿轮箱/离合 → 单机」骨架，但：

- 没有扭矩/负载；
- 没有储能；
- 不能多源并网；
- 多数设备没有物料 IO；
- 动力源受地形限制。

**属于「可半自动、未成体系」的水力/风力时代。**

---

# 4. 结构性瓶颈：为什么 TFC 卡在手工业

## 4.1 动力是转速，不是功率

`Rotation` 没有 torque/load；接多少机器都不减速。机器不「耗能」，就没有工程权衡，也没有规模化的意义。

## 4.2 单源网络 + 无储能

`addSource` 拒绝并入现有网络；没有飞轮/蓄能。水车和风车不能互补，夜间/无风就停。

## 4.3 动力源地理绑定

水车只认河流水，风车要空场且低海拔无风。工厂必须建在河边/风口，无法形成聚落级工业区。

## 4.4 物流断裂

- 砧只有原样暴露的 4 个 GUI 槽；
- 高炉燃料靠丢物品；
- 动力锤/溜槽/泵没有能力注册；
- 农田/作物没有能力接口。

机器之间无法自动传料。

## 4.5 没有「用机器造机器」

所有机械仍靠手工砧打；而曲轴、动力锤又要钢。形成「自动化需要钢，钢需要手工」的锁死。

**现实工业革命的真正分水岭，正是机床带来的自举循环。TFC 恰好缺这一环。**

## 4.6 控制只有开关

红石仅能通过 Clutch 做通断；没有调速、没有能量存储、没有自动启停策略。

---

# 5. VaporEra 突破口与科技树设计

## 5.1 核心命题

> **不要只加一台蒸汽机。要补上「用机器造机器」的正反馈链。**

```
水力/风力 → 驱动机床 → 机床造标准件 → 标准件造蒸汽机
      ↑                                      ↓
      └──────── 更多机床 ← 更大规模 ← 蒸汽机脱离地形
```

这条链一旦成立，玩家就从「手工业者」变成「工厂主」。

## 5.2 科技树总览

| 阶段 | 名称 | 动力 | 关键设备 | 玩家体验 | 现实类比 |
|---|---|---|---|---|---|
| T0 | TFC 基础 | 手工 / 水 / 风 | 砧、磨盘、动力锤、织机、泵 | 手工业 + 点状机械 | 13–15 世纪 |
| T1 | 畜力工坊 | 畜力 + 水/风 | 畜力踏车、饲料槽、机械滑槽、洒水器 | 动力不再被河流锁死，机器开始连线 | 16–17 世纪工场 |
| T2 | 机床时代 | 水/风/畜力 | 车床、钻床、镗床、标准件 | 用机器批量造机器 | 18 世纪工业革命前夜 |
| T3 | 蒸汽时代 | 蒸汽 | 蒸汽机、蒸汽锤、飞轮 | 工厂脱离地形，规模扩张 | 18–19 世纪 |
| T4 | 工业时代（后续） | 蒸汽 + 并网 | 流水线、自动农场、蒸汽矿车 | 系统化生产 | 19 世纪 |

## 5.3 T1：畜力工坊（首版 MVP）

### 5.3.1 目标

让现有水车/风车第一次真正「替玩家干活」，并让没有河流/风口的地方也能起步。

### 5.3.2 内容清单

| 内容 | 类型 | 作用 | 关键数值【设计决策】 |
|---|---|---|---|
| 畜力踏车 | Block + BE + SourceNode | 动物踩踏产生旋转动力 | 10 RPM；需成年动物、familiarity ≥0.3；扫描 3×3×2；无动物/无饲料则 0 RPM |
| 饲料槽 | Block + BE | 自动喂食附近动物 | 9 格；每 40 tick；半径 8；消耗食物 tag；familiarity +0.03 |
| 机械滑槽 | Block + BE + SinkNode | 在机器之间搬运物品 | 每 20 tick 搬 1 组；需旋转 ≥5 RPM；可过滤 |
| 洒水器 | Block + BE | 接收泵的水并浇灌农田 | 7×7 范围；每 40 tick 消耗 1 单位水；可被 TFC 泵直接灌注 |
| 磨盘自动化 | 配置 | 开启 TFC 的 `quernEnableAutomation` | `ServerConfig.java:379` |

### 5.3.3 畜力踏车设计

- **方块**：1×1×1 的踏车，动物站在上方或相邻的踏板上。
- **动力**：`SourceNode`，速度 10 RPM（约 `2π/(6*20)` rad/tick）。
- **动物判定**：每 40 tick 扫描 3×3×2 范围，找成年、familiarity ≥0.3 的动物；找到则运转，否则停转。
- **饲料消耗**：每 200 tick 消耗 1 个食物 tag 物品；没有饲料则停转，但不伤害动物。
- **维护**：动物会消耗 `uses`（工作寿命），长时间使用后进入 OLD，需更换。
- **AI【设计决策】**：首版不做复杂 AI，只要求动物在范围内；后续可加 POI + `MoveToBlockBehavior` 让动物自己走上踏车。

### 5.3.4 饲料槽设计

- 9 格库存；每 40 tick 扫描半径 8 内的动物。
- 只喂 `isHungry` 的动物；消耗 1 个食物 tag 物品。
- **不要调用 `eatFood(null)`**：TFC 的 `TFCAnimalProperties.eatFood` 会在 `player.isCreative()` 时 NPE（`TFCAnimalProperties.java:171`）。
- 正确做法：直接设置 `lastFed` + familiarity，或抽一个无玩家版本的喂食 API。
- 可选：加 POI/sensor 让动物主动靠近。

### 5.3.5 机械滑槽设计

- 从相邻/上方库存抽取，向相邻/下方库存推送。
- 使用 NeoForge `Capabilities.ItemHandler.BLOCK`。
- 需要旋转动力（≥5 RPM）；无动力时完全不工作，避免替代原版漏斗。
- 过滤槽：1 个幽灵槽，只搬匹配物品。
- **首版限制**：只对已注册 ITEM 能力的方块有效；动力锤/溜槽/泵需要 Mixin（见 5.8）。

### 5.3.6 洒水器设计

- TFC 泵的输出逻辑是直接 `placeLiquid` 到前方方块（`PumpBlockEntity.java:46-49`）；如果前方是渡槽则直接 return。
- 洒水器实现 `LiquidBlockContainer`/`SimpleWaterloggedBlock`，让泵能直接把水灌进来；然后每 40 tick 向 7×7 农田提供水分。
- 这是**不改 TFC 核心**就能修复自动灌溉的方案。
- 可选：后续用 Mixin 直接允许泵灌渡槽。

### 5.3.7 T1 验收

- [ ] 畜力踏车能驱动 TFC 的传动轴、磨盘、动力锤。
- [ ] 没有动物/饲料时停转，有动物时稳定运转。
- [ ] 饲料槽能喂饱附近动物，且不出现 NPE。
- [ ] 机械滑槽能把物品从箱子送进磨盘/织机，并把产物送出来。
- [ ] 洒水器能接受泵的水并保持农田湿度。
- [ ] 一条「箱子 → 滑槽 → 磨盘 → 滑槽 → 箱子」的连续生产线跑通。

## 5.4 T2：机床时代（核心突破）

### 5.4.1 目标

把「手工打造每一台机器」变成「用机器批量造机器」。

### 5.4.2 标准件清单【设计决策】

| 标准件 | 材料 | 用途 | 加工设备 |
|---|---|---|---|
| 铁轴 / 钢轴 | 熟铁 / 钢 | 传动、机器骨架 | 车床 |
| 齿轮 | 熟铁 / 钢 | 机器与工具 | 车床 + 钻床 |
| 轴承 | 熟铁 / 钢 | 旋转部件 | 车床 |
| 活塞杆 | 钢 | 蒸汽机 | 车床 |
| 汽缸 | 钢 | 蒸汽机 | 镗床 |
| 锅炉板 | 钢 | 锅炉 | 钻床 + 铆接 |
| 阀门 | 钢/黄铜 | 蒸汽机 | 车床 + 钻床 |
| 压力表 | 黄铜/玻璃 | 蒸汽机安全 | 手工组装 |

### 5.4.3 机床清单

| 机床 | 功能 | 输入 | 输出 | 最小转速 |
|---|---|---|---|---|
| 车床 Lathe | 车削轴、齿轮、轴承、活塞杆 | 锭/坯 + 刀具 | 标准件 | 10 RPM |
| 钻床 Drill Press | 钻孔、加工锅炉板 | 板/坯 + 钻头 | 带孔件 | 10 RPM |
| 镗床 Boring Mill | 镗汽缸、锅炉壳 | 缸坯 + 镗刀 | 汽缸/锅炉壳 | 12 RPM |

- 三者都是 `RotationSinkBlockEntity`，接入 TFC 的旋转网络。
- 配方数据驱动：`data/vaporera/recipe/machine_tool/*.json`。
- 消耗刀具耐久；刀具可用熟铁/钢制作。
- 速度越高，加工越快；低于最小转速不工作。

### 5.4.4 自举问题与解法【设计决策】

如果车床本身需要齿轮、齿轮又需要车床，就会形成死锁。解法：

1. **第一台车床**：用 TFC 砧手工打造，材料为熟铁 + 手工锉制的「粗齿轮」。
2. **粗齿轮**：在 TFC 砧上用熟铁锭 + 锉刀经过 3 步锻造得到，效率低、耐久差，但足以造出第一台车床。
3. **精密齿轮**：车床量产，用于后续所有机器。

这对应现实历史：先有手工锉齿，再有机器切齿。

### 5.4.5 T2 验收

- [ ] 玩家能在 TFC 砧上手工造出第一台车床。
- [ ] 车床能用水力/畜力驱动，生产铁轴、齿轮、轴承。
- [ ] 钻床/镗床能生产锅炉板和汽缸。
- [ ] 玩家能集齐第一台蒸汽机的全部零件。
- [ ] 标准件不能通过手工砧打直接获得（必须经过机床）。

## 5.5 T3：蒸汽时代（时代跃迁）

### 5.5.1 目标

让工厂脱离河流/风口，进入可扩张的工业化阶段。

### 5.5.2 蒸汽机设计【设计决策】

- **结构**：3×3×3 多方块，包含火箱、锅炉、汽缸、飞轮；控制器方块为 `steam_engine`。
- **输入**：燃料（木炭/煤）+ 水（流体能力）。
- **输出**：旋转动力，最高 30 RPM。
- **启动**：预热 200 tick，从 0 平滑升到 30 RPM。
- **运行**：每 400 tick 消耗 1 个燃料 + 1 单位水；水耗尽后进入过热状态。
- **过热**：若继续运行 200 tick 无水，方块损坏（不爆炸，避免破坏建筑），需要用扳手/零件修复。
- **维护**：每运行一段时间产生水垢/灰烬，需要清理；否则效率下降。
- **安全**：压力表显示当前压力；超过阈值需要手动泄压，否则停机。

### 5.5.3 蒸汽锤设计

TFC 的动力锤只能 `HIT_LIGHT`，做不了需要 draw/bend/punch 的工具头。蒸汽锤解决这个问题：

- 旋转/蒸汽驱动，放在 TFC 砧旁边。
- 读取 `AnvilRecipe` 的步骤序列，自动执行任意 `ForgeStep`。
- 需要蒸汽时代的零件（汽缸、活塞、阀门）。
- 消耗锤头耐久和少量蒸汽。
- 这是「自动生产钢工具/盔甲」的关键设备。

### 5.5.4 飞轮与并网（可选）

- **飞轮**：作为储能/缓冲，平滑蒸汽机的转速波动；首版可只做视觉 + 减少预热波动。
- **多源并网**：需要修改 TFC 的 `addSource` 单源限制（Mixin 或自己的动力网络）。首版不建议做，留到 T4。

### 5.5.5 T3 验收

- [ ] 蒸汽机能放置在任何地方并稳定输出 30 RPM。
- [ ] 水/燃料耗尽时按设计停机/过热，不会静默永动。
- [ ] 蒸汽锤能自动完成需要 draw/bend/punch 的砧配方。
- [ ] 一个完全脱离河流的工坊能连续生产钢制工具。
- [ ] 维护成本（燃料、水、水垢）在可接受范围内。

## 5.6 T4：工业时代（后续，不在首版）

- 多源并网、负载/扭矩模型。
- 自动农场（播种/施肥/收割）。
- 蒸汽矿车、传送带、自动装配。
- 蒸汽动力驱动的自动采矿。

## 5.7 动力模型设计

### 5.7.1 TFC 的速度单位

- `Rotation.speed()` 单位是 **弧度/tick**。
- 15 RPM = `2π / (4 * 20)` ≈ 0.07854 rad/tick。
- 10 RPM = `2π / (6 * 20)` ≈ 0.05236 rad/tick。
- 30 RPM = `2π / (2 * 20)` ≈ 0.15708 rad/tick。

### 5.7.2 首版：速度模型（Velocity-only）

- 不改 TFC 的 `Rotation` 语义。
- 每个 VaporEra 机器声明 `minSpeed`；低于则不工作。
- 加工进度按 `speed / 2π * workPerRevolution` 推进。
- 优点：零核心修改、兼容 TFC 水车/风车、开发快。
- 缺点：接多少机器都不减速，没有「功率预算」。

### 5.7.3 进阶：负载模型（Load model）

如果后续要做「工厂功率预算」，按以下方式实现，**不需要立刻改 TFC 核心**：

1. 每个 VaporEra 的 Sink BE 每 tick 向自己的 `PowerGrid` 报告负载（例如车床 1.0、蒸汽锤 2.0）。
2. `PowerGrid` 以 `node.network()` 返回的网络 id 为键，累计每个网络的负载。
3. 每个 VaporEra 的 Source BE 每 tick 读取自己网络的负载，计算：
   ```
   effectiveSpeed = maxSpeed * clamp(capacity / totalLoad, 0.2, 1.0)
   ```
4. 通过 `SourceNode.rotation().setSpeed(...)` 调速。
5. 每 tick/每 20 tick 重置负载表，避免残留。

**限制【已核实】**：TFC 没有公开 API 枚举网络内所有节点，所以只能统计 VaporEra 自己的机器。TFC 原生磨盘/动力锤/织机不会计入负载。若要计入，需要 Mixin（可选，配置开关）。

### 5.7.4 动力参数建议

| 动力源 | 容量 | 最高转速 | 说明 |
|---|---|---|---|
| 畜力踏车 | 1.0 | 10 RPM | 适合 1–2 台小型机器 |
| 水车 | 2.0 | 15 RPM | TFC 原生 |
| 风车 | 2.0 | 15 RPM | TFC 原生 |
| 蒸汽机 | 4.0 | 30 RPM | 可带 4–6 台机器 |

> 首版可以只实现速度模型；容量字段先保留在配置里，等 T4 再启用。

## 5.8 物流模型设计

### 5.8.1 原则

- 所有 VaporEra 机器都实现 `IItemHandler`（NeoForge `Capabilities.ItemHandler.BLOCK`）。
- 使用 TFC 的 `InventoryBlockEntity` 或标准 `ItemStackHandler`。
- 机械滑槽优先，原版漏斗作为低速备选。

### 5.8.2 TFC 设备接入策略

| 设备 | 现状 | 首版策略 |
|---|---|---|
| 磨盘、织机、动力织机、堆肥桶、坩埚、火坑、火箱、模具台、巢箱、砧、高炉 | 已注册 ITEM/FLUID | 直接用能力接入 |
| 动力锤、溜槽、泵 | 未注册 | 首版跳过；T1.1 用 Mixin 补，配置可关 |
| 农田、作物 | 无能力 | 首版不做；自动农场留 T4 |

### 5.8.3 Mixin 策略

- 放在 `compat/tfc/mixin/`，每个 target 单独一个类。
- 用配置开关控制是否启用。
- 只加能力/读取，不改 TFC 的核心逻辑。
- 版本升级时优先检查这些类。

## 5.9 维护与平衡

### 5.9.1 成本设计

| 系统 | 成本 | 目的 |
|---|---|---|
| 畜力踏车 | 饲料 + 动物工作寿命 | 不能免费替代水车 |
| 饲料槽 | 食物 | 维持 familiarity |
| 机械滑槽 | 旋转动力 | 不能替代原版漏斗的免费物流 |
| 机床 | 刀具耐久 + 动力 | 加工不是免费的 |
| 蒸汽机 | 燃料 + 水 + 水垢清理 | 工业化有持续成本 |
| 蒸汽锤 | 锤头耐久 + 蒸汽 | 自动锻造不是免费的 |

### 5.9.2 配置项建议

- `animalTreadmillSpeed`
- `animalTreadmillFeedInterval`
- `feedTroughRadius`
- `mechanicalChuteInterval`
- `sprinklerRadius`
- `steamEngineMaxSpeed`
- `steamEngineFuelPerCycle`
- `steamEngineWaterPerCycle`
- `machineToolSpeedMultiplier`
- `enableTfcMixins`
- `enableLoadModel`（T4）

### 5.9.3 平衡红线

- 不允许「无燃料永动蒸汽机」。
- 不允许「一个滑槽替代所有原版漏斗」。
- 不允许「畜力免费无限动力」。
- 自动化必须让玩家少做重复劳动，但不能消除 TFC 的生存压力。

---

# 6. 新项目技术规格（可直接照建）

## 6.1 重建方式

**推荐：重建 NeoForge 工程，而不是原地改 Forge 工程。**

原因：

- 现有 VaporEra 只有 2 个 Java 文件，且都是 MDK 示例代码；
- ForgeGradle 与 ModDevGradle 是两套构建工具；
- Forge 与 NeoForge 从 1.20.1 后分叉，没有官方迁移路径；
- 重建不会丢失任何真实功能。

**步骤：**

1. 备份整个 `VaporEra` 目录（当前不是 git 仓库）。
2. 新建 NeoForge 工程目录（或清空现有构建文件）。
3. 按 6.3–6.6 写入构建文件。
4. 按 6.2 建立包结构。
5. 加入 TFC + Patchouli 依赖。
6. 写最小主类 + 一个测试方块。
7. `gradlew runClient` 验证 TFC 能加载。
8. 再按 T1 内容逐步开发。

## 6.2 推荐目录结构

```text
VaporEra/
  build.gradle.kts
  settings.gradle.kts
  gradle.properties
  gradle/
    wrapper/
      gradle-wrapper.properties
  src/
    main/
      java/vaporera/vaporera/
        VaporEra.java                 # @Mod 入口
        config/
          VaporEraConfig.java         # ModConfigSpec
        registry/
          ModBlocks.java
          ModItems.java
          ModBlockEntities.java
          ModRecipeTypes.java
          ModRecipeSerializers.java
          ModCreativeTabs.java
        content/
          power/
            AnimalTreadmillBlock.java
            AnimalTreadmillBlockEntity.java
            SteamEngineBlock.java
            SteamEngineBlockEntity.java
            FlywheelBlock.java
            FlywheelBlockEntity.java
          machines/
            MachineToolBlock.java
            LatheBlockEntity.java
            DrillPressBlockEntity.java
            BoringMillBlockEntity.java
            SteamHammerBlock.java
            SteamHammerBlockEntity.java
          logistics/
            FeedTroughBlock.java
            FeedTroughBlockEntity.java
            MechanicalChuteBlock.java
            MechanicalChuteBlockEntity.java
            SprinklerBlock.java
            SprinklerBlockEntity.java
          items/
            StandardPartItem.java
        recipe/
          MachineToolRecipe.java
          MachineToolRecipeSerializer.java
        compat/
          tfc/
            mixin/
              TripHammerInventoryMixin.java
              SluiceInventoryMixin.java
              PumpFluidMixin.java
        util/
          PowerGrid.java
          RotationHelper.java
          MachineToolHelper.java
        datagen/
          ModBlockStates.java
          ModItemModels.java
          ModLang.java
          ModRecipes.java
      resources/
        META-INF/
          neoforge.mods.toml
        pack.mcmeta
        assets/vaporera/
          blockstates/
          models/
          textures/
          lang/en_us.json
          lang/zh_cn.json
        data/vaporera/
          recipe/
          tags/
    generated/resources/            # 数据生成输出
  libs/                             # 可选的本地 TFC/Patchouli jar
  docs/
    research/
      TFC-科技水平与突破口.md        # 本文档
  README.md
  CODE_MAP.md
  SOURCE_MAP.md
```

## 6.3 `settings.gradle.kts`

```kotlin
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        exclusiveContent {
            forRepository { maven("https://maven.neoforged.net/releases") }
            filter { includeGroupAndSubgroups("net.neoforged") }
        }
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.8.0"
}

rootProject.name = "vaporera"
```

## 6.4 `build.gradle.kts`

```kotlin
plugins {
    id("net.neoforged.moddev") version "2.0.107"
}

version = "0.1.0"
group = "vaporera"

base {
    archivesName = "vaporera"
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(21)
}

neoForge {
    version = "21.1.234"

    runs {
        register("client") {
            client()
        }
        register("server") {
            server()
            programArgument("--nogui")
        }
        register("data") {
            data()
            programArguments.addAll(
                "--all", "--mod", "vaporera",
                "--output", file("src/generated/resources").absolutePath,
                "--existing", file("src/main/resources").absolutePath
            )
        }
    }

    mods {
        create("vaporera") {
            sourceSet(sourceSets.main.get())
        }
    }
}

repositories {
    mavenCentral()
    maven("https://www.cursemaven.com") {
        content { includeGroup("curse.maven") }
    }
}

dependencies {
    // 【待确认】替换为 CurseForge 页面上的实际 project id / file id
    implementation("curse.maven:terrafirmacraft-302973:<tfc-file-id>")
    implementation("curse.maven:patchouli-306770:<patchouli-file-id>")
}

sourceSets.main {
    resources.srcDir("src/generated/resources")
}
```

如果 CurseMaven 不可用，改用本地 jar：

```kotlin
dependencies {
    implementation(files("libs/TerraFirmaCraft-NeoForge-1.21.1-<version>.jar"))
    implementation(files("libs/Patchouli-1.21.1-<version>.jar"))
}
```

> 【待确认】TFC 的 CurseForge project id 与 file id、Patchouli 的对应 id，请以实际下载页面为准。TFC 的必需前置是 Patchouli，开发客户端必须一起加入。

## 6.5 `gradle.properties`

```properties
org.gradle.jvmargs=-Xmx3G
org.gradle.daemon=false
```

## 6.6 `src/main/resources/META-INF/neoforge.mods.toml`

```toml
modLoader = "javafml"
loaderVersion = "[4,)"
license = "All Rights Reserved"

[[mods]]
modId = "vaporera"
version = "0.1.0"
displayName = "VaporEra"
authors = "VaporEra Team"
description = '''TFC 的蒸汽工业化附属模组。'''

[[dependencies.vaporera]]
modId = "neoforge"
type = "required"
versionRange = "[21.1.234,)"
ordering = "NONE"
side = "BOTH"

[[dependencies.vaporera]]
modId = "minecraft"
type = "required"
versionRange = "[1.21.1,1.22)"
ordering = "AFTER"
side = "BOTH"

[[dependencies.vaporera]]
modId = "tfc"
type = "required"
versionRange = "[1.21.1,)"
ordering = "AFTER"
side = "BOTH"
```

> 【待确认】TFC 的实际 mod 版本号格式（例如 `1.21.1-4.x.x`）需要按下载的 jar 确认；`versionRange` 先用宽松范围，发布前收紧。

## 6.7 主类骨架

```java
package vaporera.vaporera;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

import vaporera.vaporera.config.VaporEraConfig;
import vaporera.vaporera.registry.*;

@Mod(VaporEra.MOD_ID)
public final class VaporEra {
    public static final String MOD_ID = "vaporera";

    public VaporEra(ModContainer mod, IEventBus bus) {
        mod.registerConfig(ModConfig.Type.COMMON, VaporEraConfig.SPEC);
        mod.registerConfig(ModConfig.Type.SERVER, VaporEraConfig.SERVER_SPEC);

        ModBlocks.BLOCKS.register(bus);
        ModItems.ITEMS.register(bus);
        ModBlockEntities.BLOCK_ENTITIES.register(bus);
        ModRecipeTypes.RECIPE_TYPES.register(bus);
        ModRecipeSerializers.RECIPE_SERIALIZERS.register(bus);
        ModCreativeTabs.CREATIVE_TABS.register(bus);
    }
}
```

> NeoForge 1.21.1 的 `@Mod` 构造器支持 `(ModContainer, IEventBus)` 注入；TFC 自己也是这个写法（`TerraFirmaCraft.java`）。

## 6.8 注册骨架示例

```java
package vaporera.vaporera.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.item.BlockItem;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import vaporera.vaporera.VaporEra;
import vaporera.vaporera.content.power.AnimalTreadmillBlock;
import vaporera.vaporera.content.power.AnimalTreadmillBlockEntity;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS =
        DeferredRegister.createBlocks(VaporEra.MOD_ID);

    public static final DeferredBlock<Block> ANIMAL_TREADMILL =
        BLOCKS.register("animal_treadmill", AnimalTreadmillBlock::new);

    private ModBlocks() {}
}

public final class ModItems {
    public static final DeferredRegister.Items ITEMS =
        DeferredRegister.createItems(VaporEra.MOD_ID);

    public static final DeferredItem<BlockItem> ANIMAL_TREADMILL =
        ITEMS.registerSimpleBlockItem(ModBlocks.ANIMAL_TREADMILL);

    private ModItems() {}
}

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, VaporEra.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AnimalTreadmillBlockEntity>> ANIMAL_TREADMILL =
        BLOCK_ENTITIES.register("animal_treadmill",
            () -> BlockEntityType.Builder.of(
                AnimalTreadmillBlockEntity::new,
                ModBlocks.ANIMAL_TREADMILL.get()
            ).build(null));

    private ModBlockEntities() {}
}
```

> 具体 API 名称以 NeoForge 21.1.234 为准；如果 `DeferredRegister.Blocks`/`createItems` 的签名有差异，按 IDE 提示调整。

## 6.9 旋转接入骨架（畜力踏车）

```java
package vaporera.vaporera.content.power;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import net.dries007.tfc.common.blockentities.rotation.RotatingBlockEntity;
import net.dries007.tfc.util.rotation.NetworkAction;
import net.dries007.tfc.util.rotation.Node;
import net.dries007.tfc.util.rotation.SourceNode;

public class AnimalTreadmillBlockEntity extends BlockEntity implements RotatingBlockEntity {

    private final SourceNode node = new SourceNode(
        worldPosition,
        Node.ofAxis(Direction.Axis.X),
        Direction.EAST,
        0f
    ) {
        @Override
        public String toString() {
            return "AnimalTreadmillSource@" + pos();
        }
    };

    public AnimalTreadmillBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ANIMAL_TREADMILL.get(), pos, state);
    }

    @Override
    public Node getRotationNode() {
        return node;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        performNetworkAction(NetworkAction.ADD_SOURCE);
    }

    @Override
    public void setRemoved() {
        performNetworkAction(NetworkAction.REMOVE);
        super.setRemoved();
    }

    public void serverTick() {
        // 1. 扫描动物/饲料
        // 2. 计算目标速度
        // 3. node.rotation().setSpeed(speed)
        // 4. node.rotation().tick()
    }
}
```

> 关键点：
> - `SourceNode` 的 `rotation()` 返回 `Rotation.Tickable`，可以直接 `setSpeed`。
> - 源 BE 必须每 tick 调用 `rotation().tick()`，否则角度不会推进。
> - `ADD_SOURCE` 必须传 `SourceNode`；普通设备用 `ADD`。
> - 网络冲突/失效时，`performNetworkAction` 会标记 invalid，并在 4 tick 后破坏方块。

## 6.10 类职责表

| 类 | 职责 |
|---|---|
| `VaporEra` | 入口、配置、注册总线 |
| `VaporEraConfig` | 通用/服务端配置 |
| `ModBlocks/Items/BlockEntities` | 注册 |
| `AnimalTreadmillBlockEntity` | 畜力 SourceNode、动物/饲料判定 |
| `FeedTroughBlockEntity` | 自动喂食 |
| `MechanicalChuteBlockEntity` | 物品搬运、过滤 |
| `SprinklerBlockEntity` | 接水、浇灌 |
| `MachineToolBlock` | 机床公共逻辑（转速、配方、耐久） |
| `LatheBlockEntity/DrillPressBlockEntity/BoringMillBlockEntity` | 具体加工 |
| `SteamEngineBlockEntity` | 多方块、燃料/水/预热/过热 |
| `SteamHammerBlockEntity` | 自动执行砧配方步骤 |
| `PowerGrid` | （T4）按网络 id 统计负载 |
| `MachineToolRecipe` | 数据驱动配方 |
| `compat/tfc/mixin/*` | 给 TFC 设备补能力（可选） |

## 6.11 资源与数据

- **方块状态/模型**：`assets/vaporera/blockstates/*.json`、`models/block/*.json`、`models/item/*.json`。
- **语言**：`assets/vaporera/lang/en_us.json`、`zh_cn.json`。
- **配方**：`data/vaporera/recipe/*.json`；机床配方建议单独目录 `recipe/machine_tool/`。
- **标签**：`data/vaporera/tags/item/*.json`；标准件、机床刀具、饲料等。
- **数据生成**：首版可以手写 JSON；内容多后再加 datagen。

## 6.12 测试与运行

```bash
# 编译
./gradlew build

# 启动客户端（需要 TFC + Patchouli）
./gradlew runClient

# 启动服务端
./gradlew runServer

# 数据生成
./gradlew runData
```

**首轮验证清单：**

- [ ] 游戏能启动，模组列表显示 VaporEra + TFC。
- [ ] 创造模式能找到 VaporEra 标签页。
- [ ] 畜力踏车能放置、能接入 TFC 传动轴。
- [ ] 退出重进后旋转网络能重建（TFC 不存网络 NBT）。
- [ ] 没有 Mixin 报错、没有 TFC 版本冲突。

---

# 7. 实施路线与里程碑

## M0：工程重建（0.5–1 天）

- 备份旧项目。
- 写 6.3–6.6 构建文件。
- 建立包结构。
- 加入 TFC + Patchouli。
- 写最小主类 + 一个测试方块。
- `gradlew runClient` 验证。

**验收**：游戏启动，TFC 与 VaporEra 同时加载。

## M1：T1 畜力工坊（3–5 天）

- 畜力踏车 + 饲料槽 + 机械滑槽 + 洒水器。
- 配置项。
- 基础模型/贴图（可用占位）。
- 手动测试 + GameTest。

**验收**：5.3.7 全部通过。

## M2：T2 机床时代（5–8 天）

- 标准件物品 + 标签。
- 车床/钻床/镗床 + 配方系统。
- 第一台车床的手工自举配方。
- 蒸汽机零件配方。
- 数据生成/JSON。

**验收**：5.4.5 全部通过。

## M3：T3 蒸汽时代（8–12 天）

- 蒸汽机多方块 + GUI/状态。
- 蒸汽锤。
- 飞轮（可选）。
- 维护/过热/安全。
- 平衡与配置。

**验收**：5.5.5 全部通过。

## M4：T4 工业时代（后续）

- 负载/并网模型。
- 自动农场。
- 流水线/传送带。
- 兼容性扩展（JEI/EMI 等）。

---

# 8. 风险与未决问题

## 8.1 平台

- TFC 1.21.x 是 NeoForge，VaporEra 必须用 NeoForge 21.1.x。
- Forge 与 NeoForge 不兼容；Sinytra Connector 不适合深度附属模组。

## 8.2 TFC API 稳定性

- TFC 的旋转 API 是公开类，但不是 NeoForge capability；版本升级可能破坏 API。
- 固定 TFC 版本，升级时先跑兼容性测试。
- Mixins 只作为最后手段，配置可关。

## 8.3 负载模型限制

- TFC 没有公开 API 枚举网络内所有节点。
- 首版只能统计 VaporEra 自己的机器；原生设备不计入负载。
- 若要完整功率模型，需要 Mixin 或与 TFC 作者沟通。

## 8.4 许可证

- TFC 使用 EUPL 1.2（copyleft）。
- 不要复制 TFC 源码/贴图/数据到 VaporEra。
- 作为依赖链接/分发附属模组时的义务需要确认；发布前查 EUPL 兼容性。
- VaporEra 自己的许可证建议先写 `All Rights Reserved`，确认后再选。

## 8.5 性能

- 畜力踏车/饲料槽的动物扫描：限制半径与频率（40 tick）。
- 机械滑槽：限制每 tick 搬运量。
- 蒸汽机多方块：缓存结构判定，不要每 tick 全量扫描。
- 负载表：每 tick 重置，避免内存泄漏。

## 8.6 平衡

- TFC 的核心压力是季节、食物腐烂和生存。
- 自动化过强会摧毁这些循环。
- 所有机器都要有燃料/磨损/饲料成本。
- 首版建议所有数值都放配置，方便调整。

## 8.7 美术与音效

- 首版可用占位贴图；但 TFC 的风格是写实/低饱和，最终需要匹配。
- 机器音效可先用 TFC 现有音效，后续替换。

## 8.8 待确认清单

- [ ] TFC 的 CurseForge project id / file id。
- [ ] Patchouli 的对应坐标。
- [ ] TFC 实际 mod 版本号格式，用于 `neoforge.mods.toml`。
- [ ] NeoForge 21.1.234 的 `DeferredRegister.Blocks` / `DeferredItem` API 细节。
- [ ] `BlockEntityType.Builder.of(...).build(null)` 在 1.21.1 的签名。
- [ ] TFC 的 `TFCBlockEntity` 是否适合作为 VaporEra BE 基类（或直接继承 `BlockEntity`）。
- [ ] 饲料/润滑/水垢用的具体 TFC item id。
- [ ] `pack.mcmeta` 的 pack_format（1.21.1 资源 34 / 数据 48）。
- [ ] 是否需要 Patchouli 指南书（建议 M2 之后再加）。

---

# 9. 附录

## 附录 A：TFC 关键文件定位表

> 路径相对 TFC 源码根目录。

| 我想做什么 | 去哪个文件 | 关键位置 |
|---|---|---|
| 接入旋转动力 | `src/main/java/net/dries007/tfc/common/blockentities/rotation/RotatingBlockEntity.java` | 45-88 |
| 新增动力源 | `util/rotation/SourceNode.java`；参考 `WaterWheelBlockEntity.java` | 18-60；31-83,190 |
| 新增机械设备 | `util/rotation/SinkNode.java`；`RotationSinkBlockEntity.java` | 16+ |
| 改单源/并网 | `util/rotation/RotationNetworkManager.java` | 69-105 |
| 改全网同速 | `util/rotation/RotationNetwork.java` | 80-100 |
| 修泵灌渡槽 | `common/blockentities/rotation/PumpBlockEntity.java` | 46-49 |
| 给设备加物料 IO | `common/capabilities/BlockCapabilities.java` | 33-71 |
| 动力锤逻辑 | `common/blockentities/rotation/TripHammerBlockEntity.java` | 57-80,135-137 |
| 砧锻造流程 | `common/blockentities/AnvilBlockEntity.java` | 244,344,439,552 |
| 坩埚/高炉 | `CrucibleBlockEntity.java:65`；`BlastFurnaceBlockEntity.java:60,244-245` | — |
| 作物生长 | `common/blocks/crop/CropHelpers.java` | 41-227 |
| 农田养分/湿度 | `FarmlandBlockEntity.java:37-171`；`FarmlandBlock.java:121-236` | — |
| 堆肥 | `common/blockentities/ComposterBlockEntity.java` | 34-337 |
| 动物驯化/繁殖 | `common/entities/livestock/TFCAnimalProperties.java` | 76-200,255-331 |
| 奶/毛/蛋 | `livestock/DairyAnimal.java:42-77`；`WoolyAnimal.java:38-67`；`OviparousAnimal.java:214-247` | — |
| 巢箱自动化 | `common/blockentities/NestBoxBlockEntity.java` | 35-99 |
| 注册方块/BE | `common/blocks/TFCBlocks.java:493-497`；`common/blockentities/TFCBlockEntities.java:145-159` | — |
| 配置开关 | `config/ServerConfig.java` | 379,436,462,486 |

## 附录 B：TFC 手工交互清单（自动化设计用）

| 领域 | 手工操作 | 能否被 VaporEra 自动化 | 首版是否做 |
|---|---|---|---|
| 冶金 | 探矿扫描 | 否 | 否 |
| 冶金 | 淘洗/溜槽 | 部分（滑槽输入） | T1.1 |
| 冶金 | 风箱 | 是（曲轴） | 已存在 |
| 冶金 | 砧上锻造 | 是（蒸汽锤） | T3 |
| 冶金 | 高炉投料 | 是（滑槽/能力） | T1.1 |
| 冶金 | 坩埚取件 | 是（能力，需适配） | T2 |
| 种植 | 播种/施肥/收割 | 是（自动农场） | T4 |
| 种植 | 堆肥投料 | 是（滑槽） | T1.1 |
| 种植 | 浇水 | 是（洒水器/泵） | T1 |
| 畜牧 | 喂食 | 是（饲料槽） | T1 |
| 畜牧 | 挤奶/剪毛 | 是（专用机器） | T2+ |
| 畜牧 | 收蛋 | 是（巢箱 + 滑槽） | T1 |
| 畜牧 | 屠宰 | 是（屠宰机） | T3+ |
| 动力 | 曲轴/齿轮箱/离合 | 已自动化 | — |
| 动力 | 水车/风车 | 已存在 | — |
| 动力 | 畜力 | 是（踏车） | T1 |
| 动力 | 蒸汽 | 是（蒸汽机） | T3 |

## 附录 C：术语表

| 术语 | 含义 |
|---|---|
| familiarity | TFC 动物的熟悉度，0–1，影响繁殖/产物 |
| N/P/K | 氮/磷/钾，TFC 农田养分 |
| Rotation network | TFC 的旋转动力网络，单源有向树 |
| SourceNode | 动力源节点（水车/风车/创造马达） |
| SinkNode | 动力消耗节点（磨盘/曲轴/织机） |
| Capability | NeoForge 的方块能力接口（物品/流体/能量） |
| Mixin | 字节码注入，用于修改 TFC 内部行为 |
| Multiblock | 多方块结构 |
| RPM | 每分钟转数；TFC 内部用弧度/tick |

## 附录 D：关键数值速查

| 项目 | 数值 |
|---|---|
| TFC 水车/风车 | 15 RPM |
| TFC 创造马达 | 30 RPM |
| VaporEra 畜力踏车 | 10 RPM |
| VaporEra 蒸汽机 | 30 RPM |
| 木炭温度 | 1350°C |
| 煤温度 | 1415°C |
| 风箱最大加成 | +600°C，且 ≤ 基础 50% |
| 最高炉温 | ≈1950°C |
| 作物生长结算 | 每 2 游戏日 |
| 作物基础满生长 | 约 24 游戏日 |
| 堆肥配方 | 16 绿 + 16 棕 |
| 泵管道 | 16 格 |
| 泵灌注 | 32 格 |
| 轴连续上限 | 5 段 |
| 动力锤触发 | 每 180° 一次，15 RPM 约 64 tick/次 |
| 磨盘手动 | 90 tick/次 |
| 磨盘 15 RPM | 约 80 tick/次 |

## 附录 E：调查来源与验证记录

- TFC 源码：本地 `TerraFirmaCraft-1.21.x`，MC 1.21.1 / NeoForge 21.1.234（`build.gradle.kts:11-12`）。
- 构建方式：ModDevGradle 2.0.107（`build.gradle.kts:5`）。
- 许可证：EUPL 1.2（`LICENSE.txt`）。
- 已人工复核的关键结论：
  - 旋转网络单源、全网同速（`RotationNetwork.java:89-90`、`RotationNetworkManager.java:69-105`）。
  - 水车只认河流水（`WaterWheelBlockEntity.java:123`）。
  - 泵遇渡槽直接 return（`PumpBlockEntity.java:46-49`）。
  - 能力注册范围（`BlockCapabilities.java:33-71`）。
  - `Node.network()`/`rotation()` 公开，`RotationNetwork` 包私有（`Node.java:122-136`、`Rotation.java:23`）。
  - TFC 主类构造器与配置注册方式（`TerraFirmaCraft.java:104-119`）。
- 未复核/待确认的内容已在第 8.8 节列出。

---

## 变更记录

| 日期 | 改动 |
|---|---|
| 2026-10-18 | 初版调查结论 |
| 2026-10-18 | 扩展为 VaporEra 技术规格书：增加科技树、机器设计、动力/物流模型、NeoForge 工程骨架、里程碑与风险清单 |
