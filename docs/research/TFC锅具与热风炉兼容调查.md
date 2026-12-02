# TFC 锅具与热风炉兼容调查

- 调查日期：2026-10-19
- 目的：热风炉顶部像灶台，评估能否放置/加热 TFC 的锅、坩埚等方块，以及需要哪些改动
- 参考源码：`C:\Users\轩洛luo\AppData\Roaming\JetBrains\IdeaIC2025.2\scratches\TFC\TerraFirmaCraft-1.21.x`
- 参考配方：同一源码的 `src/generated/resources/data/tfc/recipe/pot`

## 1. TFC 与“锅”有关的方块

| 方块 | 作用 | 热来源 | 能否接受外部加热 |
|---|---|---|---|
| `tfc:pot`（陶锅方块） | 烹饪锅；5 个物品格 + 1000 mB 液体 + 4 个燃料格；有 GUI | 自身燃料燃烧；`PotBlockEntity` 内部维护温度 | **否**。没有注册 `BlockCapabilities.HEAT`；`IHeatable` 只是温度计/提示用的只读接口 |
| `tfc:firepit`（火坑） | 基础火坑；放上陶锅后会变成 `tfc:pot` | 自身燃料 | 不直接作为锅使用 |
| `tfc:stove`（TFC 灶） | TFC 自带的金属灶；右键放入陶锅会变成 `tfc:stove_pot` | 自身燃料 | 否 |
| `tfc:stove_pot`（灶上锅） | `StovePotBlock extends PotBlock`；取锅后变回 `tfc:stove` | 自身燃料 | 否 |
| `tfc:crucible`（坩埚） | 熔炼锅/合金锅；GUI；无燃料格 | **从下方热源接收热量** | **是**。`CrucibleBlockEntity` 注册了 `BlockCapabilities.HEAT`，通过 `IHeatConsumer.setTemperature` 接收外部温度 |
| `tfc:large_vessel`（大陶缸） | 大容量容器/混合，不是烹饪锅 | 无 | 否（没有 HEAT 能力） |

关键结论：

- TFC 的**烹饪锅不是“放在任意热源上”的容器**，而是 `FirepitBlock` 的变体；它自己烧燃料、自己算温度。
- `AbstractFirepitBlockEntity implements IHeatable`，但 `IHeatable` 只有一个 `getTemperature()`，是给温度计/工具提示读的；它**不提供** `setTemperature`。
- `HeatCapability.provideHeatTo(level, pos.above(), Direction.DOWN, temperature)` 是火坑/灶/锅向上方方块传热的方式；它查询目标方块的 `BlockCapabilities.HEAT` 能力。
- 目前 TFC 只给**坩埚**注册了 `HEAT` 能力（`BlockCapabilities.register` 中的 `TFCBlockEntities.CRUCIBLE`），没有给 `POT` 注册。
- 所以：**在热风炉上放一个普通 TFC 锅，不会因为热风炉发热而自动烹饪**；放坩埚则会（只要热风炉主动向上方提供热量）。

## 2. TFC 锅类配方

`data/tfc/recipe/pot` 共 **214** 条：

| 配方类型 | 数量 | 说明 |
|---|---:|---|
| `tfc:pot` | 145 | 普通锅配方；物品 + 液体 → 物品/液体 |
| `tfc:pot_jam` | 66 | 果酱；产出封口/未封口罐子 |
| `tfc:pot_soup` | 3 | 汤；3–5 个可用食材在水中煮 |

温度与时间：

- 温度：**196 条需要 300°C**，**18 条需要 600°C**（染料、菜籽油等）。
- 时长：300 / 500 / 1200 / 2400 tick 四档。
- 输入：最多 5 个物品原料 + 一个液体原料（通常 100 或 1000 mB 水）。
- 输出：物品、液体、果酱罐或汤；配方类型最终都继承 `PotRecipe`，判断条件是 `温度 > 配方温度`（严格大于）。

与热风炉温度对比：

- 热风炉基础目标温度 **400°C**（未鼓风）；鼓风后最高 **1000°C**。
- 因此：
  - 300°C 配方：热风炉不鼓风也能满足；
  - 600°C 配方：需要鼓风，让温度超过 600°C；
  - 所有 214 条锅配方都在热风炉的温度范围内。

## 3. 坩埚配方/金属熔点

TFC 金属熔点（`melt_temperature`）：

| 温度区间 | 代表金属 |
|---|---|
| 230–270°C | 锡、铋 |
| 400–420°C | 锌、铅 |
| 930–985°C | 多种青铜 |
| 1060–1080°C | 铜 |
| 1453–1540°C | 铁、钢 |

热风炉最高 1000°C：

- 能熔：锡、铋、锌、铅、多数青铜（≤985°C）；
- 不能熔：铜（1060–1080°C）及铁/钢。

如果希望坩埚能熔铜，需要把热风炉最高温度提高到 >1080°C（例如把鼓风加成上限从 600 提高到 700–800，或增加独立的“坩埚模式”配置），但这会改变热风炉的温度/风级平衡，需要单独确认。

## 4. 兼容方案

### 方案 A：热风炉作为 TFC 热源（推荐先做，改动最小）

在 `HotBlastStoveBlockEntity.serverTick()` 中，像火坑一样调用：

```java
HeatCapability.provideHeatTo(level, worldPosition.above(), Direction.DOWN, temperature);
```

效果：

- 热风炉上方放 `tfc:crucible`，坩埚会接收热风炉温度并熔炼；
- 不新增方块、不改模型、不改锅的配方；
- 能熔低熔点金属和多数青铜；铜/铁需要后续提高温度上限；
- 对其他实现了 `IHeatConsumer` 的 TFC/附属方块也自动兼容。

这是“热风炉 + 坩埚”的天然气灶式兼容，风险最低。

### 方案 B：完整烹饪锅兼容（推荐作为第二阶段，干净的自定义实现）

新建一个“热风炉专用锅”方块/方块实体：

- 右键热风炉顶部放入 TFC 陶锅（消耗 `tfc:ceramic/pot`）；
- 锅方块放在热风炉上方，复用 TFC 的 `PotRecipe`、`PotOutput`、GUI 和 214 条锅配方；
- 方块实体继承/复用 `PotBlockEntity` 的烹饪逻辑，但温度改为读取下方热风炉的温度，不烧锅自己的燃料；
- 锅模型单独制作（建议用 blockbench-modeler 技能做“陶锅 + 小支架”，不要直接使用 TFC 火坑锅模型，否则锅下面会多出一个火坑底座）；
- 温度映射：热风炉 400–1000°C → 锅配方 300/600°C，全部覆盖；
- 取出锅时返还陶锅，不留下火坑。

工作量：中等。需要新方块、方块实体、交互、模型、掉落和 GUI 兼容；但不需要修改 TFC。

### 方案 B2：直接用 TFC 锅方块 + 外部加热（原型方案，不推荐做最终版）

- 在热风炉上方放置 `tfc:pot` 方块，给 TFC 的 `POT` 方块实体注册一个 `HEAT` 能力包装，并给 `AbstractFirepitBlockEntity.temperature` 加访问转换器/反射，让热风炉每 tick 把温度写进去。
- 优点：代码量比 B 少，能直接复用 TFC 锅的 GUI/配方。
- 缺点：
  - 直接碰 TFC 内部字段，TFC 更新后容易失效；
  - `tfc:pot` 方块模型自带火坑底座，放在热风炉上视觉不好；
  - 取锅/掉落/转换语义需要额外处理（原生取锅会变回火坑）。
- 适合先验证玩法，不适合作为最终交付。

### 方案 C：模仿 TFC 灶的“锅替换方块”（不推荐）

- 右键热风炉放锅后，把热风炉方块转换成 TFC 的 `stove_pot`。
- 问题：锅仍然烧自己的燃料；转换期间热风炉的风/热功能消失；与“燃气灶”定位不符。
- 除非明确要“热风炉暂时变成 TFC 灶”，否则不建议。

### 方案 D：大陶缸

- `tfc:large_vessel` 没有 HEAT 能力，也不是烹饪设备；不需要兼容。

## 5. 建议顺序

1. **先做方案 A**：热风炉向上提供 TFC 热量，支持坩埚；这是最小改动、最稳的兼容。
2. **再做方案 B**：如果确认要做烹饪锅，用自定义锅方块 + 专用锅模型，复用 TFC 的 214 条锅配方；不建议用 B2 作为最终实现。
3. **温度上限**：如果希望坩埚熔铜，单独讨论把热风炉最高温度提高到 >1080°C 的平衡影响。

## 6. 待确认问题

1. 兼容目标是“只支持坩埚熔炼”，还是“必须支持陶锅烹饪”？
2. 如果做烹饪锅，锅是否消耗热风炉的燃料，还是完全靠热风炉温度（不额外烧燃料）？
3. 600°C 配方是否要求不鼓风也能做，还是必须鼓风？
4. 是否需要把热风炉最高温度提高到能熔铜（>1080°C）？
5. 锅模型是单独做（推荐），还是先用 TFC 原版锅模型占位？

## 7. 已采用的方案（2026-10-19）

用户选择**复用 Firmalife 的灶上陶锅**作为第一版：

- 新增物品 `vaporeora:wind_heat_pot`（风热炉锅）；
- 右键热风炉**顶面**，如果上方为空，放置 `firmalife:stovetop_pot` 方块，并消耗风热炉锅；
- 热风炉每 tick 调用 `HeatCapability.provideHeatTo`，但只对正上方的 Firmalife 陶锅生效（坩埚暂时不兼容）；
- Firmalife 陶锅本身会读取 `TFCRecipeTypes.POT`，因此自动继承 TFC 的 214 条锅配方以及 Firmalife 的 50 条锅配方；
- 破坏陶锅时，用 `BlockDropsEvent` 把 Firmalife 默认掉落的 `tfc:ceramic/pot` 替换成风热炉锅；
- 热风炉已加入 `tfc:solid_top_face` 标签，Firmalife 陶锅不会因为支撑检查被移除；
- Firmalife 在 `neoforge.mods.toml` 中声明为可选依赖；未安装时放锅会提示需要 Firmalife。

已知限制：

- 放置出的方块仍然是 `firmalife:stovetop_pot`，所以方块名和 GUI 标题显示 Firmalife 的 “Stovetop Pot”；物品名是“风热炉锅”。
- 如果以后要做完全独立的方块、方块实体、GUI 和模型，可以把这一版作为玩法验证，再替换为方案 B。

### 7.1 Firmalife 3.0.15 与 TFC 4.2.12 的 GUI 崩溃

打开锅 GUI 时出现：

```text
java.lang.NoClassDefFoundError: net/dries007/tfc/config/TemperatureDisplayStyle
    at com.eerussianguy.firmalife.client.screen.StovetopPotScreen.renderTooltip(...)
```

原因：TFC 4.2.12 把 `TemperatureDisplayStyle` 拆成 `ItemTemperatureDisplayStyle` 和 `ClimateTemperatureDisplayStyle`；Firmalife 3.0.15 的锅界面仍引用旧类。

处理：`client/FirmalifeScreenCompat.java` 监听 `ScreenEvent.Opening`，当要打开 Firmalife 的锅界面时，替换成 `client/StovetopPotScreenCompat.java`。兼容界面只使用原版渲染，保留 Firmalife 的背景纹理和容器槽位，不引用旧温度类，因此不会崩溃；锅的容器、配方、方块实体都不变。等 Firmalife 发布兼容 TFC 4.2.12 的版本后，可以删除这两个兼容类。

**2026-11-15 更新**：Firmalife 3.0.16 已重新编译，`StovetopPotScreen` 与 JEI `OvenCategory` 均改为引用 `ItemTemperatureDisplayStyle`，上游崩溃已修复。3.0.16 要求 TFC ≥ 4.2.13，因此项目同步升级到 TFC 4.2.16。两个兼容类和 `FirmalifeOvenCategoryMixin` 已删除，备份在 `_feature_backup_2026-11-15_firmalife_compat/`。

## 8. 关键源码位置

| 内容 | 文件 |
|---|---|
| 锅方块/交互 | `.../common/blocks/devices/PotBlock.java` |
| 锅方块实体/烹饪 | `.../common/blockentities/PotBlockEntity.java` |
| 火坑/灶/锅公共温度与传热 | `.../common/blockentities/AbstractFirepitBlockEntity.java` |
| TFC 灶与放锅转换 | `.../common/blocks/devices/StoveBlock.java`、`StovePotBlock.java` |
| 坩埚 | `.../common/blocks/devices/CrucibleBlock.java`、`.../blockentities/CrucibleBlockEntity.java` |
| 热量能力注册 | `.../common/capabilities/BlockCapabilities.java` |
| 热传递 API | `.../common/component/heat/HeatCapability.java` |
| 锅配方数据 | `src/generated/resources/data/tfc/recipe/pot/` |
