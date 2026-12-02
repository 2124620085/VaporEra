# 大型坩埚研究报告：GT6 大型坩埚 + TFC 1.21.x 坩埚

> **本文结构**
> - **第一部分（第 1–9 章）**：GT6 3×3×3 大型坩埚的渲染与投料判断。
> - **第二部分（第 10–21 章）**：TFC 1.21.x 坩埚的调查，以及在此基础上做“大型坩埚（高产、快速、硬核危险）”的设计建议。
>
> 调查对象（用户提供的本地源码）：
> - GT6：`C:\Users\轩洛luo\AppData\Roaming\JetBrains\IdeaIC2025.2\scratches\ext\gregtech6-master`（GregTech 6，LGPL-3.0）
> - TFC：`C:\Users\轩洛luo\AppData\Roaming\JetBrains\IdeaIC2025.2\scratches\TFC\TerraFirmaCraft-1.21.x`（TerraFirmaCraft，EUPL-1.2；`build.gradle.kts` 显示 MC 1.21.1 / NeoForge 21.1.234，本项目实际依赖 TFC 4.2.16，涉及具体 API 时以 jar 为准）
>
> 调查日期：2026-11-23
>
> 性质：源码阅读 + 贴图 PNG 解码验证，**未进入游戏实测**。文中“实测未验证”的内容会单独标注。
>
> 第一部分主要文件：
> - `src/main/java/gregtech/tileentity/multiblocks/MultiTileEntityCrucible.java`（大型坩埚控制器，714 行）
> - `src/main/java/gregapi/tileentity/multiblocks/MultiTileEntityMultiBlockPart.java`（墙体部件，负责代理库存/能量/流体/模具）
> - `src/main/java/gregapi/tileentity/multiblocks/TileEntityBase10MultiBlockBase.java`（结构状态与同步基类）
> - `src/main/java/gregapi/render/RendererBlockTextured.java`、`BlockTextureDefault.java`（GT6 自定义方块渲染管线）
> - `src/main/java/gregtech/loaders/b/Loader_MultiTileEntities.java`（注册）
>
> 说明：GT6 里“坩埚”有两套。单方块小坩埚是 `MultiTileEntitySmeltery`（16 U 容量，1×1×1）；第一部分只讨论 **3×3×3 多方块大型坩埚** `MultiTileEntityCrucible`。TFC 的坩埚是单方块设备，见第二部分。

---

## 0. 结论摘要

1. **渲染不是“每块墙各画各的”，而是由底部中心的控制器用一个 TileEntity 画完整座 3×3×3 坩埚。**
   - 控制器有 6 个渲染 pass：4 面墙、1 层内底、1 层液面。
   - 成型时，24 块墙体部件的 `design` 被切成 **4**，而 design 4 的 `colored` 与 `overlay` 贴图是**全透明**的（已用脚本解码 PNG 验证：16×16 全部 alpha=0），因此墙体“隐身”，只剩碰撞与代理功能。
   - 主贴图是 **48×48**（正好 3×3 方块，1 像素 = 1/16 方块），一张贴图铺满整面 3×3 墙，天然没有接缝。
2. **液面是“假流体”**：没有真实流体槽。服务器每 tick 用内容总 U 数算一个 0–255 的显示高度字节，客户端用它把一块平面抬到 `1.125 + h/150`。材质由“密度最小的材料”决定：只有这个材料本身已经熔化时才显示它的熔液贴图，否则显示灰色 `blockRaw` 兜底（注意：如果最轻的材料是固体，哪怕锅里有别的熔液，也会显示灰色）。
3. **投料判断完全不查配方表，是“材料 + 温度 + 容量”的物理模拟。**
   - 物品进槽后每 tick 处理 1 个：`OM.anydata_` 拿不到材料数据 → 直接销毁（冒白烟音效）；有数据 → 按 prefix 决定是否给矿石加成，然后 `addMaterialStacks()`。
   - `addMaterialStacks()` 先判结构成型、再判总容量 `≤ 432 U`（432 锭），然后按**重量加权平均**把新料和坩埚一起混温；新料会按“当前温度 vs 熔点”立即转成熔融目标或凝固目标。
   - 之后每 tick 做合金匹配、沸点/可燃/酸/爆炸清理、熔点状态转换。
4. **自动流体管道进不去**：顶层墙体模式名虽然叫 `ONLY_ITEM_FLUID`，但控制器没有流体槽，`IMultiBlockFluidHandler.fill()` 走基类永远返回 0。实际流体入口只有：右键手持容器、上方水龙头（faucet）浇入、下雨、以及模具/坩埚之间的 `fillMold`。
5. **能量从底层墙输入**：HU/VIS_IGNIS 加内能，CU 扣内能，KU 不进内能而是按 `1 U 空气 / 1000 KU` 注入 Air；钢的配方就是「熟铁 1 U + 空气 1 U → 钢 1 U」。
6. 超温会**整座 3×3×3 变成流动岩浆**并销毁内容；温度逼近上限（上限 −100 K）时外壳颜色转橙作为预警。

---

## 1. 方块注册与变体

注册在 `Loader_MultiTileEntities.java:1270-1277`：

| 方块名 | MTE ID | 配套墙体 MTE ID | 壳体材料 | 耐酸 |
|---|---:|---:|---|---|
| Large Steel Crucible | 17309 | 18009 | Steel | 否 |
| Large Stainless Steel Crucible | 17302 | 18002 | StainlessSteel | 是 |
| Large Invar Crucible | 17307 | 18007 | Invar | 否 |
| Large Titanium Crucible | 17306 | 18006 | Ti | 否 |
| Large Tungstensteel Crucible | 17303 | 18003 | TungstenSteel | 否 |
| Large Tungsten Crucible | 17304 | 18004 | W | 是 |
| Large Tantalum Hafnium Carbide Crucible | 17312 | 18012 | Ta4HfC5 | 否 |
| Large Adamantium Crucible | 17305 | 18005 | Ad | 是 |

注册 NBT 关键项：

```java
UT.NBT.make(
  NBT_MATERIAL, aMat,          // 壳体材料：决定熔点上限、热质量、颜色
  NBT_HARDNESS, 6.0F,
  NBT_RESISTANCE, 6.0F,
  NBT_TEXTURE, "crucible",     // 客户端贴图目录 multiblockmains/crucible/
  NBT_DESIGN, 18002,           // ★ 必须配套的墙体 MTE ID
  NBT_ACIDPROOF, T
)
```

配方是 `"hMy"`，`M` 为对应墙块。也就是说**每种坩埚只认自己那一档墙体**，不锈钢坩埚不能用钢墙拼。

墙体本身注册在 `Loader_MultiTileEntities.java:1147` 一带（例如 Stainless Steel Wall，ID 18002，`NBT_TEXTURE="metalwall"`，`NBT_DESIGNS=7`，即 0–7 八套外观）。

---

## 2. 多方块结构

### 2.1 形状

`checkStructure2()`（`MultiTileEntityCrucible.java:112-131`）：

- 控制器必须在 **底层中心**（`Main at Bottom-Center`）。
- 控制器正上方两格（y+1、y+2）必须是空气；不是空气则判失败。
- 每一层（y、y+1、y+2）的 3×3 外圈 8 格必须是同 ID 墙体；共 24 块。
- 总范围：`isInsideStructure()` = `x-1..x+1, y..y+2, z-1..z+1`。

即：3×3×3 的“空心盒子”，中心是 1×1×3 的空腔（物理上只有中间一列），顶部开口。

### 2.2 三层墙的模式不同

```java
y   (底层): MultiTileEntityMultiBlockPart.ONLY_ENERGY_IN
y+1 (中层): MultiTileEntityMultiBlockPart.ONLY_CRUCIBLE
y+2 (顶层): MultiTileEntityMultiBlockPart.ONLY_ITEM_FLUID
```

`MultiTileEntityMultiBlockPart.java:85-126` 是位掩码，**置 1 表示“禁止”**：

- `ONLY_ENERGY_IN = ~NO_ENERGY_IN`：只允许能量输入，其余全部禁止。
- `ONLY_CRUCIBLE = ~NO_CRUCIBLE`：只允许模具浇铸代理（`fillMoldAtSide`），其余禁止。
- `ONLY_ITEM_FLUID = ~(NO_ITEM | NO_FLUID)`：物品/流体四向都放行，能量/物流/模具禁止。

注意：模式只是“允许代理”，**实际能力由控制器决定**。顶层模式的物品出口和流体进出口在控制器侧都是不存在的（见第 5 章），所以实际效果是“只能从顶层塞物品”。

### 2.3 成型流程与“墙体隐身”

每个墙部件有自己的 `mTarget`（指向控制器）。`checkAndSetTarget()`（`ITileEntityMultiBlockController.java:47-77`）会把 `design` 和 `mode` 写进部件；`MultiTileEntityMultiBlockPart.setTarget()` 再调 `setDesign()`。

`checkStructure2()` 分两轮：

1. 第一轮：`design = 0`、设置三层 mode；任何一块不匹配 → 失败。
2. 只有第一轮全过，才执行第二轮：`design = 4`。

PNG 实测（解码 alpha 通道）：

| 贴图 | 尺寸 | alpha=0 像素 |
|---|---|---|
| `multiblockparts/metalwall/0/colored/side.png` | 16×16 | 0（全不透明） |
| `multiblockparts/metalwall/4/colored/side.png` | 16×16 | 256（全透明） |
| `multiblockparts/metalwall/4/overlay/side.png` | 16×16 | 256（全透明） |

所以 **design 4 是“成型专用隐身外观”**：成型后墙体部件不再参与可视渲染，整座坩埚改由控制器绘制；拆掉任意一块墙后，控制器下一次结构检查会把剩余墙全部设回 design 0，重新显形。

### 2.4 结构状态同步

`TileEntityBase10MultiBlockBase.java:176-189`：

- 服务端 `checkStructure()` 缓存 `mStructureOkay`，变化时 `updateClientData()`。
- `getDirectionData()` 的第 8 位（`0x08`）就是结构是否成型；随 `getClientDataPacket` 发给客户端。
- 客户端 `setDirectionData()` 用它恢复 `mStructureOkay`，渲染 pass 据此决定是否使用 3×3×3 的大包围盒。

### 2.5 建造辅助

- 拿建筑手杖（builder wand）右键：会尝试把缺的墙从玩家背包里放上去（`Util.checkAndSetTarget` 里的 `WD.set` 逻辑）。
- 放大镜右键：报告结构是否成型；如果这一下刚好成型，会提示 “Structure did form just now!”。

---

## 3. 渲染系统（重点）

### 3.1 总体架构

控制器把整座 3×3×3 当成“一个方块”来画：

- 渲染由 `RendererBlockTextured`（GT6 自绘 ISBRH）逐 pass 调用：
  1. `getRenderPasses2()`（`MultiTileEntityCrucible.java:609-625`）返回 6；
  2. 每个 pass 调 `setBlockBounds2()`（628-638）设置 `Block.setBlockBounds(...)`；
  3. 再调 `getTexture2()`（643-651）取该面贴图；
  4. `RendererBlockTextured.java:141-151` 逐面渲染。

因为 bounds 可以超出 0–1（负数或 >1），所以一个方块能画出 3×3×3 的几何体。渲染器对“自定义 bounds”的 pass 会关闭邻面剔除（`aFullBlock = !tNeedsToSetBounds`，见 `RendererBlockTextured.java:163-189`），因此不会被周围不透明方块裁掉。

贴图是 **48×48**（`multiblockmains/crucible/colored/{bottom,top,side}.png`，已确认 3 个文件都是 48×48 且不透明）。3 格宽 × 16 像素/格 = 48，正好 1:1 铺满整面墙。

页脚 `colored_front/*` 也是 48×48，用于 `aSide == mFacing` 的那一面；`overlay/*` 是 16×16 全透明（实测），相当于预留了叠加层但默认不显示。

### 3.2 六个渲染 pass

坐标以控制器方块的最小角为原点（0–1 是本方块）；3×3×3 外轮廓为 `[-1, 2]`。

| pass | 包围盒（x / y / z） | 画哪些面 | 贴图 | 作用 |
|---:|---|---|---|---|
| 0 | `-0.999..-0.500 / 0..3.000 / -0.999..1.999` | ±X 与顶面（跳过 Z 面、底面） | 主贴图（colored + overlay） | −X 外墙皮（0.5 厚） |
| 1 | `-0.999..1.999 / 0..3.000 / -0.999..-0.500` | ±Z 与顶面（跳过 X 面、底面） | 主贴图 | −Z 外墙皮 |
| 2 | `1.500..1.999 / 0..3.000 / -0.999..1.999` | 同 pass 0 | 主贴图 | +X 外墙皮 |
| 3 | `-0.999..1.999 / 0..3.000 / 1.500..1.999` | 同 pass 1 | 主贴图 | +Z 外墙皮 |
| 4 | `-0.999..1.999 / 0..1.125 / -0.999..1.999` | 顶面 + 底面 | 主贴图 | 内底（厚 1.125 的整块地板） |
| 5 | `-0.999..1.999 / 0..(1.125 + h/150) / -0.999..1.999` | 仅顶面 | 熔液贴图或灰色兜底 | 液面 / 固体料堆表面 |

几个容易忽略的点：

- **墙皮只有 0.5 厚，且贴在外侧**：`x ∈ [-1, -0.5]` 是 −X 墙块的“外半块”。成型后墙块隐身，于是从外面看是贴脸的外墙；从开口看进去，内壁在 `x = -0.5`，视觉空腔约 **2×2**，比物理 1×1 更宽敞。物理碰撞仍是完整 3×3 墙。
- **−0.999 而不是 −1.000**：避免与 3×3 外轮廓/相邻方块共面产生 z-fighting。
- **pass 0/2 跳过 Z 面、pass 1/3 跳过 X 面**：四块墙皮在角部互相重叠，跳过“夹在别的墙里”的面，避免内部面。
- **pass 4 的底面也画**（`SIDES_VERTICAL` = 顶+底），但被底层墙块挡住，看不到；顶面就是坩埚内底。
- **pass 5 只有顶面**，高度随显示字节变化；最大 `1.125 + 255/150 = 2.825`，低于墙体顶部 3.000，所以液面不会溢出坩埚口。

### 3.3 液面的“材质选择”和“高度”

服务器每 tick（`onServerTickPost`，336-351 行）：

```java
mDisplayedHeight = (byte) UT.Code.scale(tTotal, MAX_AMOUNT, 255, F);
mDisplayedFluid  = (tLightest == null || tLightest.mMaterial.mMeltingPoint > mTemperature
                    ? -1 : tLightest.mMaterial.mID);
if (mDisplayedFluid != oldFluid || mDisplayedHeight != oldHeight) updateClientData();
```

- `tTotal` = 所有材料 U 数之和；`MAX_AMOUNT = 16 × 3 × 3 × 3 × U = 432 U`（432 锭，约 48 m³）。
- `UT.Code.scale()`：0 为无料，255 为满；大于 0 时最小返回 1。
- `tLightest` = **密度最小**的材料（g/cm³ 最小）。液面取它，符合“轻的浮在上面”的直觉；但代码只检查“这个最轻材料本身是否已熔化”，**不会去找第二轻的熔液**——所以最轻材料若是固态（例如浮在铁水上的碳/矿渣），液面会变成灰色固体兜底。
- 客户端 `getRenderPasses2()` 再决定：
  - `mDisplayedFluid` 合法 → `OreDictMaterial.MATERIAL_ARRAY[id].getTextureMolten()`；
  - 否则 → `BlockTextureDefault.get(MT.NULL, OP.blockRaw, CA_GRAY_64, F)`，灰色粗糙面，用来表示“全是固体”。

`getTextureMolten()`（`OreDictMaterial.java:990-999`）使用材料的**液相颜色** `mRGBaLiquid` + 统一的 `INDEX_BLOCK_MOLTEN` 材质槽，并带 `glow=true`：

```java
BlockTextureDefault.get(this, IconsGT.INDEX_BLOCK_MOLTEN, aRGBa, T, aEnableAO);
// 参数：材料, 贴图槽, 颜色, aGlow=T, aEnableAO=F
```

也就是说液面是**自发光、无 AO** 的。

> 注意：液面是纯展示。控制器没有流体槽，`mContent` 是 `List<OreDictMaterialStack>`，不是 `FluidTank`。

### 3.4 颜色与熔毁预警

`getRenderPasses2()`（609-617 行）：

```java
short[] rgba = UT.Code.getRGBaArray(mRGBa);           // 方块被喷漆的颜色
if (mMeltDown) {
  rgba[0] = bind8(rgba[0] * 2 + 50);                  // R 增强
  rgba[1] = bind8(rgba[1] * 2 + 50);                  // G 增强
  rgba[2] = bind8(rgba[2] / 2 + 50);                  // B 压低 → 橙红
}
mRenderedRGBA = UT.Code.getRGBaInt(rgba);
```

- `mMeltDown` 的服务端判定：`mTemperature + 100 > getTemperatureMax(SIDE_ANY)`；`getTemperatureMax = 壳体材料熔点 × 1.10`（`HEAT_RESISTANCE_BONUS`）。
- 也就是**温度距上限还有 100 K 时就开始变橙**，给玩家反应时间；真正到上限才熔毁。
- 颜色变化后 `updateClientData()`，走 9 字节数据包。

### 3.5 一个容易忽略的贴图特性：整座外壳是全亮的

`getTexture2()` 的墙体/地板 pass 用的是：

```java
BlockTextureDefault.get(icon, mRenderedRGBA, T);   // 第三个参数 aGlow = true
```

`BlockTextureDefault.java:176-186` 中 `aGlow=true` 会设置 `mUseOwnBrightness = true`、`mBrightness = 240`，即**满亮度渲染（不受光照、无 AO）**。液面也是 glow。

从代码看，这是有意的：3×3×3 的大模型如果按局部光照采样（采的是控制器位置的亮度），在暗处会出现整面墙一块亮一块暗；满亮度至少视觉统一。代价是坩埚外壳本身像“发光方块”。复刻时可以改成正常光照 + 只让液面发光，视觉上更合理（需要实测确认原版效果）。

### 3.6 客户端同步包

`getClientDataPacket()`（594-605 行）发送 9 字节：

| 下标 | 内容 |
|---:|---|
| 0–2 | 喷漆颜色的 R/G/B |
| 3 | `getVisualData()`（控制器默认 0） |
| 4 | `getDirectionData()`：朝向低 3 位 + **结构成型标志 0x08** |
| 5 | `mDisplayedHeight`（0–255） |
| 6–7 | `mDisplayedFluid` 材料 ID 的低/高字节（short） |
| 8 | `mMeltDown`（0/1） |

`receiveDataByteArray()`（599-605 行）依次还原。触发 `updateClientData()` 的时机：

- 结构成型状态翻转（基类）；
- 显示高度或显示液体变化（每 tick 比较）；
- 熔毁预警状态翻转；
- 方块被喷漆（基类颜色同步）。

温度本身**不同步**，客户端只知道“是否接近熔毁”和“液面高度/颜色”。

### 3.7 未成型时的回退

`setBlockBounds2()` 只有在 `mStructureOkay` 时才设置 3×3×3 的包围盒；否则直接 `return T`（不设置 bounds）。按 `RendererBlockTextured` 的流程（每轮结束把 bounds 复位为 0–1），这等价于：**未成型时控制器按普通 1×1×1 方块渲染**，6 个 pass 都叠在同一个方块上，显示主贴图。因此坩埚控制器单独放下去并不难看，是一个普通坩埚方块。

> 这一条是根据渲染器代码推导的，未实测。

### 3.8 复刻时要注意的渲染坑

1. **一个 BE 画整座多方块**：渲染范围会超出自身 chunk。原版 chunk 渲染是按 section 剔除的，控制器所在 section 不可见、但隔壁 section 可见时，模型可能被整块剔除。GT6 自己写了 ISBRH，是否处理了这点需要实测；1.21.1 用 BER 时要考虑 `shouldRenderOffScreen`/超范围渲染或把模型拆到多个 BE。
2. **48×48 贴图**：3 格宽的整面墙用一张 48×48，UV 是 0–1，等于 1 像素 = 1/16 方块。仿制时不要按单方块 16×16 拼接，会出接缝。
3. **墙部件隐身 vs 剔除**：把墙体变成透明方块后，控制器的大模型仍要画；透明方块可能影响原版面剔除/排序，最好让墙体方块返回“不渲染”的模型（如 `RenderType` 空模型）并用 BE 负责外壳。
4. **高度字节只表达 0–255**：液面是阶梯式变化，不是连续流体；这样同步成本极低。
5. **碰撞与视觉不一致**：物理空腔 1×1，视觉空腔约 2×2；投射物/实体交互按物理走。复刻时可以改成视觉=物理，或接受这个“视觉放大”技巧。

---

## 4. 投料判断（重点）

### 4.1 入口总览

| 入口 | 代码位置 | 条件 | 结果 |
|---|---|---|---|
| 顶层墙体（y+2）库存代理 | `MultiTileEntityMultiBlockPart:324-344` → 控制器 `canInsertItem2` | 结构成型；槽 0 为空 | 任意物品进入 slot 0（每 tick 处理 1 个） |
| 掉落物吸附 | `MultiTileEntityCrucible.java:204` | 结构成型；槽 0 为空 | `WD.suck` 把范围内一个 ItemEntity 吸进 slot 0 |
| 顶层开口右键 | `onBlockActivated3`，459-544 | 结构成型；点在顶面 | 倒液体容器 / 取回输入物品 / 取熔液 / 刮渣 |
| 上方水龙头（faucet） | `MultiTileEntityFaucet:113-121` → 坩埚 `fillMold` | `isMoldInputSide(TOP)` = 顶面且成型 | 把熔液浇进坩埚 |
| 中层墙体（y+1）+ 模具 | `MultiTileEntityMultiBlockPart:687-694` → `fillMoldAtSide` | 模式为 `ONLY_CRUCIBLE`；成型 | 坩埚给相邻模具浇铸 |
| 下雨 | 197-202 行 | 每 600 tick；下雨；头顶无遮挡 | 加 `U × rainfall` 的水（雷暴 ×2） |
| 底层墙体（y）能量 | `doInject`，704 行 | 模式 `ONLY_ENERGY_IN` | HU/KU/CU/VIS_IGNIS |
| 生物走在上面死亡 | `onWalkOver2`，653-684 | 温度 > 320 K | 尸体变成对应材料（彩蛋） |

### 4.2 物品吸附：`WD.suck`

```java
if (!slotHas(0)) slot(0, WD.suck(worldObj, xCoord-0.5, yCoord+PX_P[2], zCoord-0.5, 2, 3, 2));
```

- `PX_P[2] = 0.125`。
- AABB：`x-0.5 .. x+1.5`、`y+0.125 .. y+3.125`、`z-0.5 .. z+1.5`，即以控制器方块中心为轴心的 **2×3×2** 盒，从底层稍上方一直罩到坩埚口以上 0.125 格。
- 这个 2×2 截面正好匹配第 3 章的“视觉空腔 2×2”；也就是**往里丢东西**和**丢在开口上方**都能被吸。
- 一次只吸一个 ItemEntity（整堆），槽满就不吸；每 tick 只处理 1 个物品，所以一整堆 64 个需要 64 tick（3.2 秒）。

### 4.3 物品资格判断

`onServerTickPost()`（208-234 行）是逐行翻译出来的规则：

```java
OreDictItemData tData = OM.anydata_(tStack);

if (tData == null) {
    slotTrash(0);                       // 无材料数据 → 销毁
    SFX.MC_FIZZ;                        // 白烟音效
} else if (tData.mPrefix == null) {
    // 无 prefix 的“纯材料物品”：主材料 + 所有副产，原样加入
    addMaterialStacks(allMaterialStacks, envTemp);
} else if (prefix == oreRaw) {
    add(targetCrushing.material, targetCrushing.amount * oreMultiplier * 1);
} else if (prefix == blockRaw) {
    add(targetCrushing.material, targetCrushing.amount * oreMultiplier * 9);
} else if (prefix == crateGtRaw) {
    add(..., * 16);
} else if (prefix == crateGt64Raw) {
    add(..., * 64);
} else if (prefix 属于 STANDARD_ORE) {
    add(..., * 1);
} else if (prefix 属于 DENSE_ORE) {
    add(..., * 2);
} else {
    // 其他一切有材料数据的物品：主材料 + 副产，原样加入
    addMaterialStacks(allMaterialStacks, envTemp);
}
```

关键结论：

- **没有“输入配方白名单”**。只要 `OM.anydata_` 能给这个物品找到材料数据，就能进；给不出（纯工具、机器、食物等没有材料关联的物品）就直接销毁并冒烟。
- **矿石有额外加成**：不是按矿石本身的材料量，而是按 `mTargetCrushing`（该矿的“碎矿产物材料与数量”）× `mOreMultiplier` × 倍率（原矿 1、原矿块 9、16 箱 16、64 箱 64、普通矿 1、致密矿 2）。所以把原矿直接丢进坩埚比先粉碎更划算/不同，这是设计选择。
- **副产也算**：`getAllMaterialStacks()` 返回主材料 + 所有 byproduct（`OreDictItemData.java:145-150`），所以合金/杂质的副产会一起进埚。
- 处理成功才 `decrStackSize(0, 1)`；失败（结构没了/满了）物品留在槽里，下 tick 重试。

### 4.4 容量判断

`addMaterialStacks()`（386-408 行）：

```java
if (checkStructure(F) && OM.total(mContent) + OM.total(aList) <= MAX_AMOUNT) { ... }
```

- `MAX_AMOUNT = 16 × 3 × 3 × 3 × U = 432 U`。
- `U = 648,648,000`，9 U = 1 m³（见 `OreDictMaterial.getWeight` 注释），所以满埚约 **48 m³、432 锭**。
- 超容量 → 整个添加操作失败，物品不消耗（留在槽里），不会“部分加入”。
- 空坩埚的 `MAX_AMOUNT - total` 也用于 KU 注空气的封顶。

### 4.5 温度混合（投料后的第一件事）

同一方法内：

```java
double w1 = OM.weight(mContent) + mMaterial.getWeight(U * 100);  // 现有料 + 坩埚本体热质量
double w2 = OM.weight(aList);                                    // 新料
mTemperature = aTemperature + sign(mTemperature - aTemperature)
             * units(|mTemperature - aTemperature|, w1 + w2, w1);
```

数学上就是**按重量加权平均**：

```
T_new = (w1 × T_old + w2 × T_in) / (w1 + w2)
```

- `w1` 里的 `mMaterial.getWeight(U*100)` 是坩埚本体热质量：壳体材料 100 U ≈ 11.1 m³ 的体积重量。不锈钢约 87 吨，所以空埚也很难被少量冷料降温——这就是“热质量”玩法。
- 新料的温度 `aTemperature`：
  - 普通物品 = 环境温度 `WD.envTemp(...)`（通常是 300 K 左右）；
  - 雨水 = 环境温度；
  - 液体容器 = 液体温度（被 clamp 到 `[熔点+25, 沸点-1]`）；
  - 水龙头/模具浇入 = 来源熔液温度。
- 所以“往热埚里丢冷锭”会瞬间拉低温度；投放量越大、拉得越多。MT 的提示也建议“分批少量投料，别一次倒太多”（`MT.java:3531-3532`）。

### 4.6 熔融 / 凝固目标转换

`addMaterialStacks()` 里，每个新料根据 **加入后** 的埚温立即决定形态：

```java
if (坩埚温度 >= 材料熔点) {
    if (投料温度 < 熔点)  -> 加入 mTargetSmelting（熔融目标）
    else                  -> 原样加入
} else {
    if (投料温度 >= 熔点) -> 加入 mTargetSolidifying（凝固目标）
    else                  -> 原样加入
}
```

- 例：把冷铁锭丢进已经熔化的铁水里 → 直接变成“熔融铁”目标材料；
- 例：把高温铁水倒进冷坩埚 → 变成“凝固铁”目标材料；
- 目标材料与数量比由材料数据定义（`mTargetSmelting.mAmount`、`mTargetSolidifying.mAmount`，按 U 折算）。

`onServerTickPost` 里还有一套**事件驱动**的转换（321-327 行）：

```java
// 只在“温度跨过熔点”或“内容刚变过(tNewContent)”时执行
if (温度 >= 熔点 && (旧温度 < 熔点 || tNewContent))        -> 转 mTargetSmelting
if (温度 <  熔点 && (旧温度 >= 熔点 || tNewContent))        -> 转 mTargetSolidifying
```

- 不是每 tick 都转，避免来回抖动；
- `tNewContent` 通过 `mContent.hashCode()` 与 tick 开始时的哈希比较得到；
- `oTemperature` 在 tick 末尾保存，供下一 tick 比较“是否跨过熔点”。

> 这一套是“材料身份”转换，不是配方：例如某些矿物的材料在熔化后会变成金属材料、数量也可能变。

### 4.7 合金判断（每 tick 一次）

合金逻辑在 236-294 行，位于**清理/沸点判断之前**，所以空气、气体可以参与合金再被清理。

```text
对 mContent 中每个材料 M：
  若 埚温 >= M.熔点：
    对 M.mAlloyComponentReferences 里的每个合金 A（去重）：
      若 埚温 >= A.熔点：
        对 A.mAlloyCreationRecipes 里的每个配方：
          把配方分量除以 U（至少 1）得到“需要几份”
          检查这些分量是否都在 mContent 里（按材料对象相等）
          统计“在埚温下还不是液体”的分量个数 tNonMolten
          若 全都在 && tNonMolten <= 1：
             conversions = min(内容量 / 分量)
             （conversions > 0 才有效）
        选择 conversions × commonDivider 最大的配方
若选中：
  对每个分量扣减 amount = units(conversions, U, 分量.mAmount)
  加入合金 amount = commonDivider × conversions
```

几个关键点：

- **必须至少有一种已熔化的材料引用了该合金**，且**合金本身已达到熔点**，才会开始匹配。
- **最多允许 1 个分量不是液体**（`tNonMolten <= 1`）。这是为了处理“高熔点元素/碳”的情况：例如钢、钨钢里的 W、C 在合金温度下可能仍是固体。`addAlloyingRecipe()`（`OreDictMaterial.java:455-466`）还会在注册时把合金熔点抬高到 `分量沸点 - 20`（元素和 Air 除外），避免分量先沸腾。
- **钢 = 熟铁 1 U + 空气 1 U**（`MT.java:3348-3349`）。空气在下一段清理里本来会被当“密度≤空气”销毁，但因为合金先执行，所以能被消耗掉做钢。这就是底层 KU 注空气→炼钢的完整链路。
- 合金配方只来自 `mAlloyCreationRecipes`。`GT_API_Post.java:820` 会为所有带 `CRUCIBLE_ALLOY` 的材料把 `mComponents` 注册成合金配方；自定义合金只要用 `addAlloyingRecipe()` 就能接入。

### 4.8 流体入口

#### 4.8.1 右键顶部

`onBlockActivated3()` 在 `SIDES_TOP` 且成型时执行，顺序是：

1. 槽 0 有东西且空手 → 把输入物品拿走，并受 1 次热伤害。
2. 没有输入物品时：若最轻材料**尚未熔化**，可以“刮渣”：
   - 空手 → 得到 `OP.scrapGt`（废料）1 个，消耗 `OP.scrapGt.mAmount`（通常 1 U 以下）；
   - 手持同类废料 → 叠加。
3. 手持液体容器：
   - `FL.getFluid(容器, T)` 取出容器里的液体；
   - **拒绝气体和酸**（`FL.gas(fluid, T) || FL.acid(fluid)` 直接跳过）——注意气体判断默认值是 `T`，无法识别的液体也会被当气体拒绝；
   - 若容器里的液体正好是某材料的 `mLiquid` → 按 `mLiquid.amount / mLiquidUnit` 换算成 U；
   - 否则用 `OreDictMaterial.FLUID_MAP` 里的材料数据换算；
   - 温度 clamp 到 `[该材料熔点 + 25, 该材料沸点 - 1]`；
   - 成功则消耗 1 个容器、返还空容器。
4. 若坩埚里有已熔化的材料，且手持的是**空容器** → 把熔液装进容器（先判断温度：`>= 熔点` 且液体温度 `< 320` 或埚温 `>= 液体温度` 才允许，避免低温容器装超高温液体？代码只是温度门槛）。

> 结论：**手动灌液体是可行的**，但必须逐桶/逐罐右键，不能用管道。

#### 4.8.2 管道为什么不行

`MultiTileEntityMultiBlockPart.fill()`（349-355 行）会转发到控制器的 `IMultiBlockFluidHandler.fill(...)`；但 `MultiTileEntityCrucible` 没有重写这些方法，走 `TileEntityBase01Root` 的默认实现：

```java
IFluidTank tank = getFluidTankFillable(aPart, side, fluid);
if (tank == null) return 0;
```

而 `TileEntityBase06Covers.getFluidTankFillable2()` 默认返回 `null`（`TileEntityBase06Covers.java:378`），坩埚也没有自己的 tank。所以**管道/漏斗/泵体的 `fill` 永远是 0**。同理 `drain`、`canFill`、`getTankInfo` 也都是空。

这也是为什么“顶层墙模式叫 `ONLY_ITEM_FLUID`”但实际只能进物品：模式放了行，控制器没有能力。

#### 4.8.3 水龙头（faucet）

`MultiTileEntityFaucet.fillMold()` 会从自身下方开始向下寻找 `ITileEntityMold`；坩埚实现了 `ITileEntityMold`：

- `isMoldInputSide(side)` = `side == TOP && checkStructure(F)`；
- `getMoldMaxTemperature()` = 坩埚温度上限；
- `getMoldRequiredMaterialUnits()` = **1 U**（每口浇 1 U）；
- `fillMold()` 调 `addMaterialStacks()`，成功返回实际加入量。

因为结构要求控制器正上方两格是空气，水龙头要放在 **y+3 或更高的开口正上方**（例如贴在一台放在墙顶的小坩埚侧面），向下探到控制器顶面（side=TOP）。右键水龙头时，它从 `mFacing` 指向的源坩埚调用 `fillMoldAtSide()` 取液，再向下灌入坩埚（`MultiTileEntityFaucet.java:137-146`）。这是半自动的“浇入”入口：一次把源坩埚里该材料的整份内容倒过来（受目标容量限制；整份放不下时退化为只倒 1 U），需要玩家右键或红石/自动拉取（`mAutoPull`）触发。`getMoldRequiredMaterialUnits()=1` 只用于“所需单位”的展示/判断，不是每次只倒 1 U。

#### 4.8.4 模具浇铸（坩埚出料）

`fillMoldAtSide()`（546-556 行）：

```java
if (checkStructure(F))
  for (OreDictMaterialStack tContent : mContent)
    if (tContent != null && 温度 >= tContent.mMaterial.mMeltingPoint
        && tContent.mMaterial.mTargetSmelting.mMaterial == tContent.mMaterial) {
      long n = aMold.fillMold(tContent, mTemperature, aSideOfMold);
      if (n > 0) { tContent.mAmount -= n; return T; }
    }
```

- 只给“已经处于最终熔融形态”的材料浇铸（`mTargetSmelting == 自己`），避免把还没转换的矿/中间态倒出去。
- 中层 8 块墙都允许模具代理；玩家把模具贴在中层墙的任意侧面即可。
- 模具自己的 `getMoldMaxTemperature` 会拒绝超温（模具会被烧掉/变岩浆），所以不是所有坩埚都能配所有模具。

### 4.9 能量投料

`doInject()`（704 行）+ `ENERGYTYPES`（699 行）：

```java
KU  (动能): 若 size*amount > 0 且控制器上方(y+1)有氧气:
             注空气 amount = min(MAX_AMOUNT - 现有量, size*amount * U/1000)
HU  (热):   mEnergy += |size * amount|
VIS_IGNIS:  mEnergy += |size * amount|   // 和 HU 同分支
CU  (冷):   mEnergy -= |size * amount|
```

- **KU 不加热**，只按 `1000 KU = 1 U 空气` 注入 Air；氧气判定 `WD.oxygen(world, x, y+1, z)`（主世界恒 true，Galacticraft 太空维度需要供氧）。
- HU/CU/VIS 直接改内部能量 `mEnergy`。
- `getEnergyDemanded = Long.MAX_VALUE - mEnergy`：对热源表现为“几乎无限需求”，所以燃烧室/加热器会一直往里灌。
- 输入尺寸：min 1、recommended 2048、max `Long.MAX_VALUE`；`doEnergyInjection` 还会检查 `|size| >= min`。

加热公式（353-365 行）：

```java
long required = 1 + (long)(tWeight / KG_PER_ENERGY);   // KG_PER_ENERGY = 100
long conversions = mEnergy / required;                  // 本次能把多少 K 转成温度
mEnergy -= conversions * required;
mTemperature += conversions;
mCooldown = 100;                                        // 5 秒内不降温
```

- `tWeight = 壳体重量 + 内容物重量`（kg）。
- 即：**每 100 kg 让每 K 的成本 +1 HU，另有 1 HU 固定开销**；不锈钢空埚约 87.8 吨 → `1 + 877` ≈ 878 HU / K。
- 有能量转换时 `mCooldown=100`，之后 `mCooldown` 每 tick 减 1；`<=0` 时每 10 tick 向环境温度靠 1 K。
- 温度下限被强制在 **200 K**：`mTemperature = max(mTemperature, min(200, envTemp))`。

### 4.10 清理与危险判断（每 tick，合金之后）

297-328 行按顺序处理每个内容物：

| 条件 | 行为 |
|---|---|
| `null` / `MT.NULL` / `MT.Air` / `amount <= 0` | 移除 |
| 密度 ≤ 空气密度（0.0012 g/cm³） | 销毁 + 白烟（空气、氢气等） |
| 温度 ≥ 沸点 | 销毁 + 白烟；沸点 ≥ 320 对周围实体灼烧；≥ 2000 生成火焰 |
| 温度 > 313 K 且材料可燃且非不可燃/非熔炼类 | 销毁 + 白烟（燃烧） |
| 含 `EXPLOSIVE` | 清空内容、爆炸（强度按量 1–8）并 return |
| 含 `ACID` 且坩埚不耐酸 | 清空内容 + **坩埚消失**（`setToAir`） |
| `温度 >= 熔点` 且（旧温度 < 熔点 或 内容刚变） | 转 `mTargetSmelting` |
| `温度 < 熔点` 且（旧温度 >= 熔点 或 内容刚变） | 转 `mTargetSolidifying` |

注意顺序：**合金（4.7）在清理之前**，所以空气能先被钢消耗；否则空气会先被“密度 ≤ 空气”销毁。

### 4.11 熔毁

367-378 行：

```java
if (mTemperature > getTemperatureMax(SIDE_INSIDE)) {
    SFX.MC_FIZZ;
    GarbageGT.trash(mContent);                 // 内容全毁
    // 对 5 格内实体灼烧、生成火
    for (i = -1..1) for (j = -1..1)
        for (y = 0..2)
            world.setBlock(x+i, y, z+j, flowing_lava);   // 整座 3×3×3 变岩浆
    return;
}
```

- `getTemperatureMax = mMaterial.mMeltingPoint × 1.10`（壳体材料）。
- 到上限不是“慢慢坏”，而是**整座结构（包括控制器和 24 块墙）直接变成流动岩浆**，内容清空。
- 提前 100 K 的橙色外观预警在 3.4 节。

### 4.12 每 tick 顺序（伪代码）

```text
onServerTickPost(tick):
    envTemp = 环境温度
    hash = mContent.hashCode()

    if 结构未成型:
        每 10 tick 向 envTemp 靠 1 K
        温度下限 200 K
        每 1200 tick 或库存变化时重试结构检查
        return

    每 600 tick：下雨且有天空视野 -> 加雨水
    槽 0 为空：吸附范围内 1 个掉落物

    若槽 0 有物品：
        取材料数据（无 -> 销毁）
        按 prefix 决定加入方式（矿石走 targetCrushing × 倍率）
        addMaterialStacks()（成型 + 容量 + 混温 + 熔/固目标）

    合金匹配（选 conversions×divider 最大的配方；最多 1 个非液态分量）
    清理/危险/熔融-凝固转换（见 4.10）
    计算显示高度、显示液体；变化则 updateClientData()
    oTemperature = mTemperature

    能量换温度（HU/VIS 加，CU 减；KU 注入空气）
    cooldown / 自然降温
    温度下限 200 K
    超上限 -> 整座变岩浆
    更新 mMeltDown 预警外观
```

> 坩埚通过 `ITileEntityServerTickPost` 注册到 `GT_API_Proxy.SERVER_TICK_POST`（175-180 行），在普通 TileEntity tick 之后再跑，避免与漏斗/管道同 tick 的读写顺序问题（这是设计意图，未实测）。

---

## 5. 数值与公式速查

| 项目 | 值 | 来源 |
|---|---|---|
| 材料单位 U | 648,648,000；9 U = 1 m³ | `CS.java:120`、`OreDictMaterial.java:1391-1399` |
| 容量 MAX_AMOUNT | `16 × 3 × 3 × 3 × U = 432 U`（432 锭，约 48 m³） | `MultiTileEntityCrucible.java:79` |
| 液面显示 | `h = scale(total, 432U, 255)`；`y = 1.125 + h/150`（最高 2.825） | 349、635 |
| 热质量 | 壳体 `getWeight(U×100)` + 内容物重量 | 336、388 |
| 加热 | `required = 1 + weight/100`；`ΔT = mEnergy / required` | 353-359 |
| 温度上限 | 壳体材料熔点 × 1.10 | 416-418 |
| 熔毁预警 | 温度 + 100 > 上限 | 380 |
| 降温 | 每 10 tick 向环境 1 K；加热后冷却 100 tick | 355-365 |
| 温度下限 | 200 K | 193、365 |
| 吸附范围 | 控制器中心 ±1（2×3×2），y+0.125 起 | 204 |
| 雨水 | 每 600 tick，`U × rainfall`，雷暴 ×2 | 197-202 |
| KU → 空气 | 1000 KU = 1 U 空气 | 704 |
| 钢配方 | 熟铁 1 U + 空气 1 U → 钢 1 U | `MT.java:3348` |
| 每秒最多处理 | 1 物品/tick（受槽 0 单堆限制） | 216、232 |
| 熔液贴图 | 材料液相色 + `INDEX_BLOCK_MOLTEN` + glow | `OreDictMaterial.java:990-999` |

---

## 6. 对 1.21.1 / NeoForge 复刻的启示

> 本项目是 NeoForge 1.21.1 + TFC，不能直接搬 GT6 的 1.7.10 API；下面只给结构性建议。

### 6.1 渲染

- GT6 的做法等价于：**控制器 BE + 一个覆盖 3×3×3 的 BER**，墙块用“空模型/透明 blockstate”隐藏。
- 1.21.1 里更稳妥的拆分：
  - 控制器仍放一个普通方块（未成型时显示普通模型）；
  - 成型后控制器 BER 画：4 面墙（可合并为 4 个 `VertexConsumer` 大面）+ 内底 + 液面；
  - 墙块 blockstate 切到 `air`/无模型（或用 `BlockEntityWithoutLevelRenderer` 类似的空渲染），但保留碰撞和 Capability（物品/能量/流体代理）。
- 贴图：整面墙一张 48×48（或按你的 3×3×3 尺寸算），不要拼 16×16。
- 液面：一个可缩放高度的面 + 半透明/自发光材质；高度用 0–255 同步即可。1.21.1 可以用 `RenderType.entityTranslucentEmissive` 或自定义 `RenderType`，再用 `PoseStack.scale` 控制高度。
- 颜色/熔毁：顶点色 tint + 液面材质替换；数据同步用 `BlockEntity#getUpdateTag/getUpdatePacket` 或自定义 packet（高度 1 字节 + 液体 ID 2 字节 + 颜色 3 字节 + 标志 1 字节）。
- 注意 chunk 剔除：BER 跨 section 时，`shouldRenderOffScreen()` / `getViewDistance` 或把每面墙的渲染挂到对应墙块 BE 上（更省心）。GT6 是一个 BE 全画，1.21.1 拆成 4 个墙 BE 各画一面也可以，但要统一高度/颜色数据。
- 如果要保留“墙块有碰撞但不渲染”：1.21.1 的 `Block#getRenderShape` 返回 `INVISIBLE`，同时 BE 负责外观；替换 blockstate 时要同步 Capability 与 `getCollisionShape`。

### 6.2 投入/判断

- GT6 的核心其实是一个**材料堆 + 温度**模型，而不是“配方机器”。如果按 TFC 的金属/温度体系复刻：
  - 物品侧：一个 1 格输入槽（每 tick 消费 1 个），用 `ItemStack` 的材料标签映射到内部 `MaterialStack`；
  - 容量：`总 U ≤ 432`；
  - 混温：按质量加权平均（需要给每种材料一个密度/热容，TFC 的 `Metal` 有 heat capacity/melting point，可直接用）；
  - 状态转换：`molten / solid` 两种形态，按“温度跨过熔点 / 新料加入”事件驱动；
  - 合金：维护一张“合金 → 分量”表（钢 = 熟铁 + 空气），每 tick 只选转换量最大的一个配方；允许最多 1 个非液态分量（碳/钨）。
- 如果不想做得这么“物理”，也可以保留同一套输入规则，但把合金改成显式配方表（更可控、好做 JEI），代价是失去 GT6 那种“任意比例连续合金”的手感。
- 流体：GT6 的经验是**不要把展示用液面和真实流体槽混在一起**。要么像 GT6 一样只做展示 + 手动容器；要么在 1.21.1 里给控制器一个真正的 `FluidTank`，让管道可用，再用 tank 内容驱动液面渲染（更符合 NeoForge 习惯）。
- 模具/水龙头：TFC 的坩埚/浇筑道体系已经写死只认 `CrucibleBlockEntity`（见 `SOURCE_MAP.md` 的 TFC 1.21.x 浇筑道/坩埚条目），如果要接 GT6 式模具，需要另做桥接或仿写，不要指望 TFC 原生浇筑道直接认。

### 6.3 设计取舍

| GT6 选择 | 好处 | 代价 |
|---|---|---|
| 一个 TE 画整座 3×3×3 | 无接缝、状态集中 | chunk 剔除/光照/性能风险 |
| 墙块 design 4 透明 | 省掉“渲染谁”的分支 | 依赖贴图全透明；拆墙后要等结构重检才恢复外观 |
| 假液面 + 高度字节 | 同步便宜、无流体逻辑 | 不能用管道/不能抽取真实流体 |
| 无输入配方白名单 | 任何有材料数据的物品都能熔，自由度高 | 玩家可能误销毁物品；需要 UI/文档提示 |
| 合金每 tick 自动匹配 | 连续比例、可自动炼钢 | 配方不透明，JEI 难表达 |
| 满亮度外壳 | 暗处也看得清 | 失去光照层次，像发光方块 |

---

## 7. 参考文件与行号索引

| 主题 | 文件 | 关键位置 |
|---|---|---|
| 坩埚控制器 | `gregtech/tileentity/multiblocks/MultiTileEntityCrucible.java` | 77 类声明；78-80 常量；91-109 NBT；112-131 结构；184-384 tick；204 吸附；208-234 物品判断；236-294 合金；297-328 清理/转换；336-351 显示；353-365 加热；367-378 熔毁；386-408 添加材料；410-442 温度/模具；459-544 右键；546-556 模具出料；594-605 同步；607-651 渲染 |
| 墙体部件 | `gregapi/tileentity/multiblocks/MultiTileEntityMultiBlockPart.java` | 75 类；85-126 模式位；199-221 target；233-236 部件渲染；324-344 库存代理；349-396 流体代理；398-420 漏斗/水龙头；498-... 能量代理；687-694 模具代理 |
| 结构状态基类 | `gregapi/tileentity/multiblocks/TileEntityBase10MultiBlockBase.java` | 176-189 结构检查/方向位同步 |
| 多方块注册 | `gregtech/loaders/b/Loader_MultiTileEntities.java` | 1270-1277 八种大坩埚；1147 起为钢墙 |
| 渲染器 | `gregapi/render/RendererBlockTextured.java` | 100-161 世界渲染主循环；163-189 面渲染/剔除 |
| 贴图对象 | `gregapi/render/BlockTextureDefault.java` | 176-186 glow 构造 |
| 熔液贴图 | `gregapi/oredict/OreDictMaterial.java` | 990-999 `getTextureMolten`；1391-1399 重量公式；455-466 合金注册 |
| 矿石/物品数据 | `gregapi/oredict/OreDictItemData.java` | 145-150 `getAllMaterialStacks` |
| 钢配方 | `gregapi/data/MT.java` | 3348-3349 熟铁 + 空气 |
| 合金注册 | `gregapi/GT_API_Post.java` | 820 |
| 常量 | `gregapi/data/CS.java` | 120 U；492-501 PX_P；1908 INDEX_BLOCK_MOLTEN |
| 贴图资源 | `assets/gregtech/textures/blocks/machines/multiblockmains/crucible/` | 48×48 主贴图；overlay 全透明 |
| 墙体资源 | `assets/gregtech/textures/blocks/machines/multiblockparts/metalwall/{0..7}/` | design 0 不透明；design 4 全透明 |

---

## 8. 未验证与存疑

1. **未进入游戏实测**：以上均为源码/资源推导。特别是“未成型时回退成普通 1×1 方块渲染”和“满亮度外壳”的实际观感，需要实机确认。
2. **墙体 design 4 是否在所有情况下都恢复 design 0**：代码上结构检查第一轮会重设 design 0，但触发时机依赖 `mStructureChanged`/定时重检；拆墙瞬间到重检之间存在短暂“墙已没了但还隐身”的可能（未实测）。
3. **管道不能注液**：这是从 `TileEntityBase06Covers.getFluidTankFillable2()` 默认返回 `null` 推出来的。如果 GT6 还有其他流体路由（例如某些版本的物流/漏斗走 `ITileEntityFunnelAccessible`），当前坩埚也没有实现该接口，结论仍成立；但如果你的整合包加了第三方桥接，需要另行验证。
4. **48×48 贴图在 0.5 厚墙皮上的顶面 UV**：`RenderBlocks` 会把整张 48×48 贴图铺到 3×0.5 的顶面上（拉伸），实际观感未验证；如果复刻时觉得顶边纹理不对，考虑单独给顶面一段 UV。
5. **`mDisplayedFluid` 用“密度最小”材料**：这是代码行为；如果两种材料密度相同，顺序取决于 `mContent` 的列表顺序（`addToList` 合并后的插入顺序）。
6. **合金的 `tNonMolten <= 1` 是否允许 0 个非液态**：允许（0 ≤ 1）；也就是所有分量都已熔化时正常合金。该条件主要是为了容纳碳/钨这类高熔点分量。
7. **KU 注空气的氧气判定**：主世界恒 true；在 Galacticraft 太空维度需要方块位置有氧气。其他维度（如果 mod 提供类似维度）是否按主世界处理，取决于 `WD.oxygen` 的兼容代码。

---

## 9. 一句话总结

GT6 的大型坩埚把“多方块外观”和“材料物理”都推到了极简：**一个控制器 TE 画完整座 3×3×3、墙体成型后变透明贴图；投料不查配方，只查材料数据、容量和温度，靠熔点/沸点/合金分量表驱动一切**。复刻时最值得借鉴的是“显示液面与真实流体解耦”“48×48 整面贴图”“墙块隐身 + 控制器整体渲染”这三招；最需要重新设计的是自动流体输入和合金配方的可发现性（JEI）。

---
---

# 第二部分：TFC 1.21.x 坩埚调查（大型坩埚设计前置研究）

> 源码：`C:\Users\轩洛luo\AppData\Roaming\JetBrains\IdeaIC2025.2\scratches\TFC\TerraFirmaCraft-1.21.x`
> 版本线索：`build.gradle.kts` 为 MC 1.21.1 / NeoForge 21.1.234；本项目实际依赖 TFC 4.2.16。本文按该源码快照描述，若与 4.2.16 jar 行为不一致，以 jar/实测为准。
> 性质：源码阅读，**未进入游戏实测**。吞吐数字是按默认配置做的估算，不是实测值。

## 10. 一句话结论

TFC 的坩埚是**单方块、时间闸门型**设备：它不消耗燃料、没有内容物热质量、没有过热/熔毁/蒸汽，只做三件事——

1. 把下方热源的温度“抄”到自己身上；
2. 把 9 个输入槽里的物品慢慢加热，到该物品的 `heating` 配方温度就瞬间熔化，熔液进入内部的 `FluidAlloy`；
3. 按 `alloy` 配方的比例区间判断“现在倒出来是什么合金”，从输出槽（1 mB/tick）或侧面流体接口（无速率限制）取出。

因此它的平衡点是**时间 + 热源 + 手动物流**，不是燃料或危险。做一个“产量高、快”的大型坩埚，等于把这些成本拿掉，必须用**新的成本（燃料/热质量/危险/维护）**补回来——这正是“水蒸气伤害”这类设计要解决的问题。

## 11. 方块、方块实体与数据

### 11.1 方块

`CrucibleBlock`（`common/blocks/devices/CrucibleBlock.java`）：

- 单方块，`DeviceBlock`，`InventoryRemoveBehavior.SAVE`：**破坏时把内容存进物品组件**，坩埚作为物品保留内容物（指南也明确说“破坏坩埚不会销毁内容”）。
- 形状：底座 `3..13, 0..2, 3..13`；四面墙 `1..15`、高 `1..16`；与相邻 `ChannelBlock`（浇筑道）连接时向外伸出 3×2×6 px 的连接臂（blockstate 的 N/E/S/W）。
- 右键打开 GUI；潜行右键交给默认交互（可以贴着它放方块）。
- 比较器输出：按内部熔液量返回 1–15（`hasAnalogOutputSignal` / `getAnalogOutputSignal`，仅 `crucibleEnableAutomation` 开启时）。
- 物品尺寸 HUGE；空坩埚 HEAVY，有内容 VERY_HEAVY。
- Tooltip 会列出内容物和液体量；`displayItemContentsAsImages` 开启时显示 3×3 物品图标。

### 11.2 方块实体

`CrucibleBlockEntity`（`common/blockentities/CrucibleBlockEntity.java`）：

- `TickableInventoryBlockEntity<CrucibleInventory>`，实现 `ICalendarTickable`、`IHeatable`。
- `SLOTS = 10`：输入 0–8（3×3），输出 9。
- 每格堆叠上限 **1**（`getSlotStackLimit`），因为每件物品有独立温度。
- 每格缓存一个 `HeatingRecipe`（`cachedRecipes`，`setAndUpdateSlots` 时刷新）。
- 温度字段：`temperature`（当前）、`targetTemperature`、`targetTemperatureStabilityTicks`、`lastFillTicks`、`fastPourSlot`/`fastPourTicks`。
- 每 tick 服务器逻辑：见第 12–14 章。

`CrucibleInventory`（内部类）：

- 持有 `InventoryItemHandler`（10 格）和 `FluidAlloy alloy`（不是普通 `FluidTank`）。
- `FluidContainerInfo`：只接受有 `FluidHeat` 数据的流体；容量 = `TFCConfig.SERVER.crucibleCapacity`（默认 **4000 mB**）。
- 实现 `IHeatConsumer`：`getTemperature()` 返回坩埚温度；`setTemperature()` 只升不降。
- `isMolten()`：结果流体的 `FluidHeat` 不存在（空）或 `温度 > meltTemperature`。

### 11.3 配置默认值

`ServerConfig.java:407-412`：

| 配置 | 默认 | 含义 |
|---|---:|---|
| `crucibleCapacity` | 4000 | 内部熔液容量（mB），上限 `FluidAlloy.MAX_ALLOY` |
| `cruciblePouringRate` | 4 | 模具/容器往坩埚里倒：每 4 tick 1 mB |
| `crucibleFastPouringRate` | 1 | 按住 Shift 快倒：每 1 tick 1 mB |
| `crucibleEnableAutomation` | true | 是否允许漏斗/管道/比较器等自动化 |
| `deviceHeatingModifier` | 1 | 设备升温倍率（热源自身） |
| `itemHeatingModifier` | 1 | 物品在设备内升温倍率 |
| `itemCoolingModifier` | 0.8 | 物品冷却倍率 |

### 11.4 数据驱动内容

TFC 的坩埚完全依赖数据包，不需要为每种金属写代码：

- `data/<ns>/tfc/item_heat/...`：物品热容、锻造/焊接温度。
  例：铜锭 `heat_capacity = 2.857143`。
- `data/<ns>/tfc/fluid_heat/...`：熔液熔点、比热容。
  例：铜 `melt_temperature = 1080.0`、`specific_heat_capacity = 0.008571429`；钢 1540；熟铁/生铁 1535；青铜 950；未知金属 400。
- `data/<ns>/recipe/heating/...`：`ingredient` + 可选 `result_item` + 可选 `result_fluid` + `temperature` + `use_durability`。
  例：铜锭 → 100 mB 铜液 @1080；普通孔雀石 → 25 mB 铜液 @1080（贫 15 / 富 35 / 小 10）。
- `data/<ns>/recipe/alloy/...`：`contents` 的百分比区间 + `result` 流体。
  例：青铜 = 铜 88–92% + 锡 8–12%；弱钢 = 钢 50–70% + 镍 15–25% + 黑青铜 15–25%。

## 12. 热量系统

### 12.1 热源怎么加热坩埚

- `BlockCapabilities.HEAT` 注册在 `TFCBlockEntities.CRUCIBLE` 上，提供者是 `crucible.getInventory()`（`BlockCapabilities.java:55`）。
- 热源每 tick 调 `HeatCapability.provideHeatTo(level, pos.above(), Direction.DOWN, 热源温度)`（`HeatCapability.java:302-309`），坩埚收到后执行 `CrucibleInventory.setTemperature`。
- 热源：火坑/木炭炉/火箱向上供热，高炉向下供热；任何实现 HEAT 能力的方块都可以。
- 坩埚本身**不消耗燃料**；燃料由下方热源消耗。

### 12.2 温度怎么变化（这里有一处值得注意的实现）

按该源码快照：

```java
// CrucibleInventory.setTemperature
if (temperature >= crucible.temperature) {
    crucible.temperature = temperature;                       // 直接改当前温度
    crucible.targetTemperatureStabilityTicks = 5;             // 只更新稳定计数
    crucible.markForSync();
}
```

而 `serverTick` 又是：

```java
if (temperature != targetTemperature) temperature = HeatCapability.adjustTempTowards(temperature, targetTemperature); // 默认 1°C/tick
if (targetTemperatureStabilityTicks > 0) targetTemperatureStabilityTicks--;
if (targetTemperature > 0 && targetTemperatureStabilityTicks == 0) {
    targetTemperature = HeatCapability.adjustTempTowards(targetTemperature, 0);
}
```

但整个类里**没有任何地方把 `targetTemperature` 调高**（只有 NBT 读取和向 0 衰减）。

结果（按代码推导）：

- 有热源持续供热时，坩埚温度≈热源温度（每 tick 被热源直接写成热源温度，随后被 `serverTick` 往 0 拉 1°C）。
- 热源消失后，坩埚以 1°C/tick 冷却。
- “目标温度 + 5 tick 稳定”这套逻辑在当前快照里基本是**残留/未生效**的；注释写的“setTemperature() sets for the next 5 ticks”与实际代码不符。

> 这是该源码快照的行为。TFC 4.2.16 的实际 jar 可能不同（这块代码历史上有过“设置 targetTemperature、再以 1°C/tick 逼近”的写法）；做大型坩埚前建议先反编译 4.2.16 核对 `CrucibleInventory#setTemperature`。**不要基于注释做设计**。

### 12.3 热源自身的温度

以木炭炉为例（`CharcoalForgeBlockEntity`）：

- 燃料决定 `burnTemperature`：木炭 = **1350°C**，燃烧 1800 tick（90 秒）。
- 每 tick `adjustDeviceTemp(temperature, burnTemperature, airTicks, isRaining)`：
  - 向目标移动 1°C/tick（`deviceHeatingModifier`）；
  - 有风箱（`airTicks > 0`）时正向 2°C/tick、负向 0.5°C/tick；
  - 风箱可把目标最多提高 `min(4×airTicks, 600)`，且不超过目标的 50%（木炭炉 1350 + min(600, 675) = **1950°C**）；
  - 下雨时目标 −300°C。
- 火坑/火箱同理；高炉向下供热。

所以坩埚能到的最高温度由热源决定：木炭炉 1350°C（无风箱）→ 约 1950°C（满风箱）。钢（1540°C）必须靠风箱或更高档热源。

### 12.4 物品升温

`serverTick` 对每个输入槽：

```java
HeatCapability.addTemp(inputHeat, crucible.temperature, 2 + crucible.temperature * 0.0025f);
```

- 修饰值 `2 + 0.0025T`；`addTemp` 会先取物品当前温度（其间已按 `itemCoolingModifier` 冷却），再加 `(itemCoolingModifier - 1 + 修饰值 × itemHeatingModifier) / 物品热容`。按默认值换算，**净升温 ≈ `(修饰值 - 1) / 物品热容` 每 tick**（例如修饰值 5.375、热容 2.857 → 1.53°C/tick）。
- 温度永远不会超过坩埚温度（`addTemp` 会截断到目标）。
- 所以：**热容越小、坩埚越热，物品熔化越快**；同一批物品并行加热。
- 例：坩埚 1350°C，铜锭（热容 2.857）约 1.53°C/tick，从 0 到 1080 约 **35 秒**；坩埚 1600°C，钢锭（1540°C）约 1.75°C/tick，约 **44 秒**。
- 物品如果是预先加热过的（例如先在火坑/炉子里烧红），放进坩埚会**立刻满足温度**并瞬间熔化——这是 TFC 玩家常用的提速技巧。

### 12.5 一个关键的平衡事实：没有内容物热质量

- 坩埚温度只由热源决定，**与内部有多少金属无关**。
- 往坩埚里加冷物品、倒冷金属，**不会降低坩埚温度**；能量只体现在“物品自己慢慢升温”的时间上。
- 因此 TFC 坩埚的瓶颈是**时间**，不是燃料。大型坩埚如果只是把时间缩短，就会变成纯上位替代；必须另外加成本（见第 18 章）。

## 13. 投料与熔化

### 13.1 输入规则

- 9 个输入槽，每槽 1 件，可放任意 `HeatCapability.has(stack)` 的物品（不限于金属）。
- 没有“配方白名单”：没有 `HeatingRecipe` 的物品只会被加热，永远不会变化。
- 输出槽只接受“带流体能力的物品”（模具/容器），`isItemValid` 会检查。

### 13.2 熔化判定

`serverTick` 对每个输入槽：

```java
IHeat inputHeat = HeatCapability.get(inputStack);
HeatCapability.addTemp(inputHeat, crucible.temperature, 2 + crucible.temperature * 0.0025f);

HeatingRecipe recipe = cachedRecipes[slot];
if (recipe != null && recipe.isValidTemperature(inputHeat.getTemperature())) {
    ItemStack outputItem = recipe.assembleItem(inputStack);   // 通常是空（金属）或副产物
    FluidStack outputFluid = recipe.assembleFluid(inputStack); // 熔液
    FoodCapability.applyTrait(outputItem, BURNT_TO_A_CRISP);
    inventory.setStackInSlot(slot, outputItem);
    inventory.fill(outputFluid, EXECUTE);                     // ← 返回值被忽略
    markForSync();
}
```

要点：

- 判定是 `物品温度 >= 配方温度`，**瞬间完成**，没有“熔化进度条”。
- 熔液通过 `FluidAlloy.fill` 进入内部；配方可以同时给物品和流体（例如陶器烧制、砖块），也可以只给流体（金属）。
- 食物类物品会被打上“烧焦”词条（如果配方产物是食物）。
- **重要坑：`fill` 的返回值被忽略。** 坩埚满（4000 mB）时，输入物品仍然会被消耗（槽位被替换成产物），但熔液加不进去 → **物品/熔液凭空消失**。高吞吐自动化如果不管输出，就会稳定丢料。做大型坩埚时必须先 `simulate` 容量再决定是否熔化。

### 13.3 模具/容器往坩埚里倒

- 输入槽里如果放的是**装有熔融金属的模具**（`IMold` 且 `isMolten()`），每 tick 尝试 `FluidHelpers.transferExact(mold, crucible.inventory, 1)`，即 1 mB。
- 成功后设置 `lastFillTicks`：
  - 普通：`cruciblePouringRate`（默认 4 tick / mB）；
  - 快速：`crucibleFastPouringRate`（默认 1 tick / mB），需要 `fastPourTicks > 0` 且 `fastPourSlot` 匹配。
- **`lastFillTicks` 是全局共享的“节流阀”，但同一 tick 内是批量结算的**：代码在循环前算一次 `canFill = lastFillTicks <= 0`，循环里不会重新检查；所以到点的那一 tick 里，**每个槽都可以各倒 1 mB**（9 槽最多 9 mB），然后 `lastFillTicks` 进入 4 tick 冷却。等效上限约 9 mB/4 tick（≈2.25 mB/t），不是每槽独立、也不是 0.25 mB/t。
- GUI 里把鼠标悬停在模具上按住 Shift 会发 `PourFasterPacket`，服务器 `setFastPouring(slot)`（20 tick 快速倒料）；快速倒料时冷却变为 1 tick，同样按“到点批量”结算。

### 13.4 右侧/顶部流体接口

- 顶部（`Direction.UP`）可以 `fill` 任意有 `FluidHeat` 的熔液，速率由调用方决定（没有坩埚侧的限制）。
- 侧面/水平方向可以 `drain`，同样没有 1 mB/t 的限制；只要 `isMolten()` 为真。
- 所以“坩埚只能 1 mB/t 输出”只适用于**输出槽自动装模具**那条路径；管道从侧面抽液可以很快。这一点常被忽略。

## 14. 产出、自动化、红石、持久化

### 14.1 输出槽

`serverTick` 末尾：

```java
if (inventory.isMolten()) {
    FluidStack out = inventory.drain(1, SIMULATE);
    FluidStack remainder = Helpers.mergeOutputFluidIntoSlot(inventory, out, temperature, SLOT_OUTPUT);
    if (remainder.isEmpty()) inventory.drain(1, EXECUTE);
}
```

- 每 tick 只处理 **1 mB**。
- 输出槽的物品必须是带 `IFluidHandler` 的物品（模具/容器）；`mergeOutputFluidIntoSlot` 会把熔液灌进去，并把物品温度提升到坩埚温度。
- 如果输出槽放的是空槽/非容器，`remainder` 不为空 → 不抽液，坩埚继续积累。
- 模具满了以后就不再接收；需要换模具或走侧面管道/浇筑道。

### 14.2 自动化面

`crucibleEnableAutomation` 开启时（`CrucibleBlockEntity.java:197-207`）：

| 面 | 物品 | 流体 |
|---|---|---|
| 顶面 | 插入输入槽 0–8 | `fill`（只进） |
| 水平四侧 | 输出槽 9：可插入/可抽出 | `drain`（只出） |

- 输入槽不暴露给水平面，输出槽不暴露给顶面；这是刻意的“输入在上、输出在侧”布局。
- 侧面抽输出槽的物品（模具）适合自动化换模具；熔液本身建议走流体接口。
- 比较器按熔液量输出 1–15 红石信号。

### 14.3 破坏与持久化

- `InventoryRemoveBehavior.SAVE` + `collectImplicitComponents`：把 10 格物品和 `FluidAlloy` 写进 `CrucibleComponent`，把温度写进 `HeatComponent`（热容 = `2.0 + 熔液热容`）。
- 因此破坏坩埚会掉出“装有内容物”的坩埚物品；重新放下后内容还在。
- 注意：热坩埚物品带有 `HeatComponent` 温度（`collectImplicitComponents` 里写入 `2.0 + 熔液热容`、`temperature`）；它是否会烫伤玩家取决于 TFC 的物品热量规则，本文未验证。坩埚**方块本身**没有接触伤害（`CrucibleBlock` 没有 `stepOn`/`entityInside` 伤害）。

## 15. 合金系统（FluidAlloy）

### 15.1 数据结构

`FluidAlloy`（`util/FluidAlloy.java`）：

- 内部是 `Object2DoubleMap<Fluid>`，记录每种流体的**精确小数 mB**；总量 `amount`。
- 不是“一个槽里一种流体”：可以同时存在铜、锡、铅……；单种流体不能单独抽出。
- `getResult()`：
  - 0 种 → 空；
  - 1 种 → 该流体；
  - 多种 → 查 `AlloyRecipe`；没有匹配 → `tfc:metal/unknown`（未知金属，熔点 400°C）。
- `drain()` 按比例扣减每种分量，返回“结果流体”的对应量；`fill()` 直接累加分量。
- 防复制：`MAX_ALLOY = Integer.MAX_VALUE - 2`，`EPSILON = 1/(2+MAX_ALLOY)`；容量不能超过 `MAX_ALLOY`。

### 15.2 配方匹配

`AlloyRecipe` 的 `contents` 是每个分量的**比例区间**（0–1），例如青铜：

```json
copper 0.88–0.92, tin 0.08–0.12 → tfc:metal/bronze
```

匹配时：

- 忽略占比 < EPSILON 的微量分量；
- 每种分量必须落在区间内；
- 不允许出现配方之外的分量（`inputsNotMatched` 必须为空）；
- 如果内容里已经包含“结果流体”本身，会先把它扣掉再匹配（`FluidAlloy.matches`）。

所以 TFC 的合金是“**比例窗口**”，不是 GT6 的“最大转化量”。玩家需要精确控制配比；倒料慢速正是为此。

### 15.3 对大型坩埚的启示

- **必须复用 `FluidAlloy`**，否则会失去 TFC 的合金语义、JEI 数据和导入导出组件的兼容性。
- 容量可以放大到 16000–32000 mB（远低于 `MAX_ALLOY`，安全）。
- 如果要做“自动配比”，建议在 GUI 里显示每个分量的当前百分比和目标区间（像 TFC 的合金列表），而不是自己重写合金算法。
- `getResult()` 会缓存；频繁 `fill`/`drain` 会清缓存并重新查配方。高吞吐时注意不要在每 tick 多次 `getResult()`。

## 16. 渲染与 GUI

### 16.1 方块模型

`assets/tfc/models/block/crucible.json`：

- 底座 `3..13 × 0..2 × 3..13`；
- 四面墙 `1..15`，高 `1..16`；
- 顶面用 `#top`，侧面用 `#side`；
- `blockstates/crucible.json` 是 multipart：主体 + 四个方向的 `crucible_connection`（相邻浇筑道时显示连接臂）。
- 没有动态模型；内部液体由 BER 画。

### 16.2 液面 BER

`CrucibleBlockEntityRenderer`（30 行）：

```java
float height = (fluidAmount / capacity * 13f + 2f) / 16f;   // 2..15 px
RenderHelpers.renderFluidFace(poseStack, fluidStack, buffer,
    3f/16, 3f/16, 13f/16, 13f/16, height, combinedOverlay, combinedLight);
```

- 液面是一个 10×10 px 的平面（3..13），高度随容量线性变化（2..15 px）。
- 颜色/贴图来自合金结果流体的 sprite。
- 没有气泡、蒸汽、温度发光；上方是空的。
- 注意：**渲染只用流体量，不用温度**；因此客户端不需要同步温度就能画液体。温度只在 GUI 里通过 `ContainerData` 同步。

### 16.3 GUI

`CrucibleScreen`（190 行）：

- 背景 `textures/gui/crucible.png`，比标准箱子高 55 px。
- 3×3 输入槽（`26+18×列, 82+18×行`），输出槽（`152,100`）。
- 左侧温度计：51 px 高，对应 0–1600°C（`Heat.scaleTemperatureForGui`），悬停显示 `heatTooltipStyle` 的温度文本。
- 右侧熔液区：36×31 px 的流体 sprite，高度按容量；上方显示结果流体名称；下方最多 3 行“金属名 + 单位 + 百分比”，可拖动滚动条查看全部组分。
- 按住 Shift 悬停模具 → 发送 `PourFasterPacket`。

### 16.4 对大型坩埚的启示

- 单方块 BER 画 10×10 px 液面很简单；多方块需要自己决定“每格液面”还是“整个内腔一张液面”。
- 如果液面颜色/发光要随温度变化，需要把温度同步到客户端（TFC 原版没有）。
- GUI 的“温度计 + 合金组分列表 + 模具快倒”三件套值得保留；大型坩埚还要加危险提示（蒸汽压力、炉衬温度、排烟状态）。

## 17. 与 GT6 大型坩埚的对比
| 维度 | GT6 Large Crucible | TFC Crucible |
|---|---|---|
| 形态 | 3×3×3 多方块，墙体代理 | 单方块 |
| 容量 | 432 U（432 锭，约 48 m³），无真实流体槽 | 4000 mB（40 锭），`FluidAlloy` 真实流体 |
| 原料 | 任意有材料数据的物品；矿石按碎矿产物 × 倍率给加成 | 任意有 `HeatCapability` 的物品；按 `heating` 配方，矿石直接出 10/15/25/35 mB |
| 熔化条件 | 材料熔点 + 温度状态机，瞬间转换 | 物品自身温度 ≥ 配方温度，瞬间转换 |
| 加热 | HU/KU/CU 能量 + 内容物热质量 + 混温 + 100 kg/HU | 下方热源直接设定温度；无内容物热质量 |
| 合金 | 材料分量表 + 最大转化量；允许 1 个固态分量；空气参与炼钢 | `FluidAlloy` 比例窗口；结果动态判定；无匹配 → 未知金属 |
| 输出 | 墙面模具代理 / 右键装容器 / 无管道 | 输出槽 1 mB/t；侧面流体接口无速率限制；浇筑道/模具台 |
| 自动化 | 顶层物品、底层能量；无流体管道 | 顶面物品+流体入、侧面物品+流体出；比较器 |
| 危险 | 熔毁→整座岩浆、酸腐蚀、爆炸、沸点、灼烧 | 基本没有；只有热源的火/接触伤害 |
| 破坏 | 内容物直接销毁 | 内容物存进物品组件，可搬运 |
| 渲染 | 单 TE 画整座 3×3×3；假液面；48×48 贴图 | 方块模型 + BER 一张 10×10 液面 |

一句话：**GT6 是“材料物理 + 多方块整体渲染”，TFC 是“数据驱动配方 + 精确比例合金 + 单方块时间闸门”**。大型坩埚如果做在 TFC 体系里，应该继承 TFC 的数据和合金语义，而不是照搬 GT6 的材料堆。

## 18. 大型坩埚设计建议（高产、快速、硬核危险）

> 以下是根据两份源码和本项目现状给出的设计建议，不是已经确定的需求。数值都是起点，最终以实测手感为准。

### 18.1 先算清 TFC 的吞吐基线

按默认配置估算（未实测）：

- 9 个输入槽并行；每件物品约 35–45 秒从 0 升到熔点（取决于坩埚温度与金属）。
- 理论熔化吞吐：9 件 / 35–45 秒 ≈ **12–15 锭/分钟**（铜更快，钢更慢）。
- 输出槽：1 mB/t = 20 mB/s = **12 锭/分钟**。
- 所以默认 TFC 坩埚的实际上限 ≈ **12 锭/分钟**（输出槽成为瓶颈）；如果从侧面用管道抽液，瓶颈回到熔化（12–15 锭/分钟）。
- 容量 4000 mB：满埚在 1 mB/t 下要 200 秒排空；侧面管道可以很快。

“大型坩埚”如果要明显更强，建议目标：

| 指标 | TFC 基线 | 大型坩埚建议 |
|---|---:|---:|
| 容量 | 4000 mB | 16000–32000 mB（4–8×） |
| 输入槽 | 9 | 27（3×3×3 或 3 层 9 槽） |
| 物品升温 | 1× | 2–4×（或增加“预热仓”让物品先到 800°C+） |
| 输出 | 1 mB/t（槽） | 4–16 mB/t（多输出口/侧面管道） |
| 倒料 | 每 4 tick 一批（每槽 1 mB） | 每 1 tick 一批（每槽 1 mB，或按端口独立计时） |
| 热源 | 单面 | 底面 + 侧面 2–4 个热源，取最高/加权 |
| 结构 | 1 块 | 3×3×3 耐火砖多方块；控制器 + 排烟口 + 浇铸口 |

注意：如果容量和输出都放大，**熔化速度必须同步放大**，否则只是“更大的缓存”，手感不会变快。

### 18.2 吞吐实现要点

1. **槽位与热量**：更多槽位是最直接的并行度；每槽仍然 1 件，避免堆叠温度问题。
2. **批量升温**：把 TFC 的 `addTemp` 修饰值乘一个系数（例如 ×2/×3），或给大型坩埚加“预热仓”——冷料先被废气/炉壁预热，再进入主槽。后者更有 TFC 味，也更省性能。
3. **输出端口**：不要只依赖 1 mB/t 的输出槽；提供侧面流体接口（复用 TFC 的 `getSidedFluidInventory` 语义）和/或底部/侧面浇铸口。
4. **防丢料**：熔化前先 `simulate` 容量；满了就暂停并给出 GUI/音效提示。TFC 原版满埚会静默吞料，大型坩埚不能继承这个坑。
5. **合金语义**：直接复用 `FluidAlloy` + `AlloyRecipe`；不要自己写比例判断。
6. **热源聚合**：多方块可以接受多个 HEAT 来源；建议取最高温度（避免平均后反而更冷），或按接触面积加权。要防止“用 9 个火坑把温度叠到 5000°C”这类漏洞。
7. **热质量（可选，但推荐）**：给大型坩埚加内容物热质量，让“倒一炉冷料”真的会降温，需要更多燃料/更久回温。这是把 TFC 的“时间成本”换成“燃料成本”的关键，也是大型化的代价。

### 18.3 硬核危险设计

目标：让“产量高、快”有真实代价，而不是纯上位替代。建议从下面挑 3–5 条，不要一次全上。

> 前置事实：**TFC 原版坩埚不接受水**。`CrucibleInventory.INFO.canContainFluid` 要求 `FluidHeat.get(fluid) != null`，水没有 `fluid_heat` 数据，所以水桶/管道/下雨都不会在 TFC 坩埚里产生蒸汽。大型坩埚要做“水蒸气伤害”，必须**自己开一个“水/湿料”入口**（例如允许水桶右键、专门的水口、湿矿石/雪球输入），并自己定义蒸汽行为；不能指望原版 `FluidAlloy` 帮你处理水。实现上建议**水单独一个槽/罐，不进入 `FluidAlloy`**，只在“水接触高温熔液”时结算蒸汽，否则水和金属混在一起会破坏合金语义。

| 危险 | 触发 | 效果 | 缓解/提示 | 复用的 TFC/本项目机制 |
|---|---|---|---|---|
| **水蒸气灼伤** | 水/冰/雪/湿物品进入 >100°C 的坩埚；下雨落入开口；向热坩埚倒水 | 半径 3–5 的蒸汽爆发：灼伤伤害（随温度/水量）、击退、`TFCParticles.STEAM`、短暂降温；封闭时可能爆炸 | 保持干燥、加盖/雨棚、穿防护；蒸汽云可见/有声 | `TFCParticles.STEAM`；自定义 `ModDamageTypes.STEAM_SCALD`（参考 `pot`/`grill` 的 `"effects": "burning"`）；本项目的呼吸/毒气云系统可作为蒸汽云载体 |
| **接触灼烧** | 站在坩埚上/贴近高温坩埚 | 持续 `hotFloor` 伤害；温度越高伤害越高 | 护栏、警示粒子、温度计 | `Block#stepOn`（`CharcoalForgeBlock`/`MoltenBlock` 先例）；`damageSources().hotFloor()` |
| **熔毁/开裂** | 温度超过炉衬额定（例如耐火砖 1600°C、高级炉衬 1800–2000°C） | 炉衬裂开、熔液泄漏（生成熔液/岩浆、点燃周围）、结构损坏、内容物损失 | 炉衬等级、温度上限、裂纹粒子/音效 | 仿贝塞麦的炉衬 tier 与损坏逻辑；`MoltenBlock` 的 `stepOn`/粒子 |
| **毒烟** | 熔化硫化物/含砷/含锌矿石（黄铜矿、闪锌矿、方铅矿等） | 释放 SO₂/砷/锌烟；无排烟时在坩埚周围形成毒云；有排烟时进入 `SmokeNetwork` | 建排烟口/烟囱、口罩/呼吸器、先焙烧 | 本项目 `SmokeNetwork`/`ToxicGasSink`/`RoastingHazard`/呼吸系统；与现有焙烧链一致 |
| **溢流** | 超过容量仍继续熔化/倒料 | 熔液溢出（伤害/点燃），而不是静默消失 | 容量条、比较器、自动停料 | `MoltenFluidBlock`/`MoltenBlock` 的伤害与火焰 |
| **热冲击** | 反复冷料/湿料入炉 | 炉衬耐久下降；到 0 时开裂/泄漏 | 炉衬维护（耐火黏土/耐火砖修复） | 仿贝塞麦炉衬；物品/方块耐久 |
| **密封爆炸** | 加盖 + 水/蒸汽无法排出 | 压力积累 → 爆炸（可配置开关） | 泄压阀/排气口 | 本项目的加压/泄压阀经验（杀菌锅） |

实现上建议：

- 新增 `ModDamageTypes.STEAM_SCALD`（`ResourceKey` + `data/vaporeora/damage_type/steam_scald.json` + 中英文死亡消息），`"effects": "burning"`，与 TFC 的 `pot`/`grill` 保持一致。
- 蒸汽云如果要做成持续区域，优先复用本项目已有的毒气云/呼吸判定，而不是新写一套；区别只是蒸汽伤害是“灼烧”而不是“中毒”。
- 视觉：`TFCParticles.STEAM` + 声音（嘶嘶/爆沸）；高温时的红色/橙色提示与温度计联动。
- 数值上建议“伤害高、范围小、可预防”：例如 1200°C 埚 + 1000 mB 水 → 半径 4、6–10 点灼伤；小量水只有蒸汽和少量伤害。避免变成无条件秒杀。

### 18.4 兼容性红线（很重要）

TFC 的多处代码**写死只认 `CrucibleBlockEntity`**：

- `ChannelBlock.activate` 用 `level.getBlockEntity(pos.relative(dir), TFCBlockEntities.CRUCIBLE.get())` 找坩埚（`ChannelBlock.java:215-225`）。
- `ChannelFlow.fromCrucible(Level, CrucibleBlockEntity, BlockPos)` 参数就是 TFC 的坩埚类型（`ChannelFlow.java:47`）。
- `MoldTableBlockEntity` 从 `TFCBlockEntities.CRUCIBLE` 取坩埚，`getFluidHandlerIfAppropriate(CrucibleBlockEntity, ...)` 参数写死（`MoldTableBlockEntity.java:73-155`）。
- 本项目已有机器也写死：贝塞麦（`BessemerConverterBlockEntity:716/788`）、熔炼炉（`SmeltingFurnaceBlockEntity:247/270`）、浸出槽（`LeachingVatBlockEntity:166`）、金属冷凝器（`MetalCondenserBlockEntity:324/1030`）。

因此，**如果大型坩埚是一个全新的方块实体，它不会自动接入 TFC 浇筑道/模具台，也不会被本项目的现有机器识别**。三条路线：

1. **接口 + 改造（推荐 MVP）**：定义一个项目内接口（例如 `MetalCrucible`，包含 `getFluidHandler(side)`、`getTemperature()`、`isMolten()`、`getAlloy()`），把本项目的机器改成“认接口”；TFC 浇筑道/模具台暂不支持，靠大型坩埚自己的浇铸口/输出槽。
2. **Mixin**：把 `ChannelBlock.activate`、`ChannelFlow.fromCrucible`、`MoldTableBlockEntity` 的 `CrucibleBlockEntity` 写死点改成“接口或 TFC 类型”。兼容性最好，但跟 TFC 版本绑定，升级要复查。
3. **混合核心**：大型坩埚的多方块中心放一个**真正的 `tfc:crucible`**，控制器只做“加速/扩容/危险”的外壳。这样 TFC 浇筑道、模具台、本项目机器全部照旧工作；代价是容量/槽位仍受 TFC 单坩埚 4000 mB / 9 槽限制（除非结构里放多个核心，复杂度高）。

如果目标是“先做出来、能玩”，建议路线 1；如果“必须和 TFC 浇筑道无缝”，建议路线 2；如果不想到处改代码，路线 3 最稳但上限低。

### 18.5 推荐 MVP 与阶段

**P1（验证手感，不急着多方块）**

- 单方块“大型坩埚”：容量 8000 mB、18 个输入槽（或 2 页 9 槽）、升温 ×2、输出 4 mB/t。
- 复用 `FluidAlloy`、`FluidHeat`、`HeatingRecipe`、`HeatCapability`、`CrucibleComponent` 的持久化思路。
- 先不做蒸汽；只做“满埚防丢料 + 接触灼烧 + 温度提示”。
- 目的：确认“更快更大”是否好玩、数值是否失衡。

**P2（多方块 + 危险 v1）**

- 3×3×3 耐火砖结构；控制器 + 至少一个热源面 + 一个排烟口 + 一个浇铸口。
- 水蒸气灼伤 + 蒸汽云；下雨/湿料触发。
- 输出走侧面管道/浇铸口；TFC 浇筑道暂不接。
- GUI 复用 TFC 的“温度计 + 合金列表”思路，加容量/危险提示。

**P3（硬核化）**

- 炉衬 tier + 磨损/开裂/熔毁；毒烟（接 `SmokeNetwork`）；溢流；密封爆炸（可选）。
- 兼容层：项目机器改用接口；评估是否 Mixin TFC 浇筑道/模具台。
- JEI/指南：把危险、炉衬、容量、合金区间写清楚。

## 19. TFC 参考文件索引

| 主题 | 文件 | 关键位置 |
|---|---|---|
| 方块 | `common/blocks/devices/CrucibleBlock.java` | 53 类；56-86 形状；101-105 属性；108-119 打开 GUI；121-128 形状；136-148 尺寸/重量；151-163 浇筑道连接；170-188 比较器；190-220 tooltip/内容 |
| 方块实体 | `common/blockentities/CrucibleBlockEntity.java` | 56 类；58-61 槽位；63 稳定 tick；65-164 serverTick；90-145 输入/熔化/倒料；152-163 输出；197-207 自动化面；247-250 isItemValid；262-266 堆叠 1；289-314 组件持久化；317-335 NBT；337-351 配方缓存/快倒；361-486 CrucibleInventory（容量/合金/热消费者） |
| 渲染 | `client/render/blockentity/CrucibleBlockEntityRenderer.java` | 18-30，液面高度 26 行 |
| GUI | `client/screen/CrucibleScreen.java`、`common/container/CrucibleContainer.java` | 55-74 快倒；113-175 温度/合金；178-189 tooltip；Container 50-59 槽位 |
| 模型 | `assets/tfc/models/block/crucible.json`、`blockstates/crucible.json` | 底座/四壁/连接臂 |
| 热量 | `common/component/heat/HeatCapability.java` | 123-148 温度逼近；159-195 设备温度；204-212 冷却；214-239 物品加热；302-309 供热 |
| 热能力注册 | `common/capabilities/BlockCapabilities.java` | 55 坩埚 HEAT |
| 合金 | `util/FluidAlloy.java` | 42-56 上限/EPSILON；122-146 fill；158-193 drain；205-223 结果；266-328 比例匹配 |
| 流体热数据 | `util/data/FluidHeat.java` | 32-41 record；106-109 热容 |
| 熔化配方 | `common/recipes/HeatingRecipe.java` | 41-46 codec；85-110 产物；141-144 温度判定 |
| 配置 | `config/ServerConfig.java` | 407-412 坩埚；627-629 加热倍率 |
| 燃料 | `data/tfc/tfc/fuel/charcoal.json` | 1350°C / 1800 tick |
| 数据示例 | `data/tfc/tfc/fluid_heat/copper.json`、`item_heat/copper/ingot.json`、`recipe/heating/metal/ingot/copper.json` | 1080°C / 2.857143 / 100 mB |
| 浇筑道硬编码 | `common/blocks/devices/ChannelBlock.java`、`util/ChannelFlow.java` | 215-225；47 |
| 模具台硬编码 | `common/blockentities/MoldTableBlockEntity.java` | 73-155 |
| 伤害先例 | `common/TFCDamageTypes.java`、`generated/.../damage_type/pot.json`、`grill.json`；`blocks/MoltenBlock.java`、`devices/CharcoalForgeBlock.java` | 22-35；stepOn 伤害 |
| 蒸汽粒子 | `client/particle/TFCParticles.java` | 37；`PotBlock`/`BarrelBlock`/`HotWaterBlock` 的使用 |
| 本项目相关 | `registry/ModDamageTypes.java`、`content/breath/`、`content/smoke/`、`content/steelmaking/BessemerConverter*` | 自定义伤害类型；毒气/呼吸；多方块/BER/炉衬 |

## 20. 未验证与存疑（TFC）

1. **未进游戏实测**；吞吐、温度、伤害数值都是按默认配置估算。
2. **`targetTemperature`/稳定 tick 的实现疑点**：本快照的 `setTemperature` 直接写当前温度，`targetTemperature` 从不被调高；注释与实际代码不一致。4.2.16 jar 可能不同，务必核对。
3. **满埚吞料**：代码上 `fill` 返回值被忽略；未实测确认是否真的丢熔液（按代码是）。
4. **侧面管道无速率限制**：`getSidedFluidInventory().drain()` 没有内置上限，但实际管道每 tick 调用的量由管道决定；未实测具体吞吐。
5. **热源顺序**：热源与坩埚的 tick 顺序可能影响“热源温度−1°C”这种细节；未实测。
6. **`IMold` 的适用范围**：输入槽倒料只认 `IMold`（模具/部分容器），不是任意流体容器；具体哪些物品可倒以 `IMold.get` 注册为准。
7. **4.2.16 与本快照的差异**：本项目依赖的是 4.2.16；如果大型坩埚要直接引用 TFC 内部类/字段，建议以 jar 反编译结果为准，并在 `SOURCE_MAP.md` 记录版本。

## 21. 第二部分一句话总结

TFC 坩埚的强项是**数据驱动 + `FluidAlloy` 精确比例合金 + 单方块简单可靠**，弱项是**吞吐完全被“9 槽 × 每件 35–45 秒 + 1 mB/t 输出”卡住，而且没有任何危险/热质量**。做大型坩埚时，最稳的路线是**复用 TFC 的 `FluidAlloy`/`FluidHeat`/`HeatingRecipe`/`HeatCapability` 语义**，用“更多槽位 + 更大容量 + 更快端口 + 热质量/燃料成本”换产量，用“蒸汽灼伤/接触灼烧/毒烟/炉衬熔毁/溢流”换刺激；同时提前处理 TFC 浇筑道/模具台和本项目现有机器对 `CrucibleBlockEntity` 的硬编码。
