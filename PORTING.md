# PersonalSpace 1.12.2 移植说明

Minecraft 1.7.10 / GTNH 版 PersonalSpace（约 7500 行 Java）到 **Minecraft 1.12.2 (Forge 14.23.5.2847)** 的完整移植。

## 构建

```bash
# 首次（会下载并反编译 Minecraft，需要网络与数分钟）
gradlew setupDecompWorkspace

# 构建
gradlew build
# 产物：build/libs/PersonalSpace-1.12.2-1.1.1.jar

# 开发环境运行
gradlew runClient
gradlew runServer
```

已在本机验证：`setupDecompWorkspace` / `build` / `runClient` / `runServer` 全部成功，客户端与专用服务器均无崩溃报告。

## 工具链

| 项目 | 取值 |
| --- | --- |
| Minecraft | 1.12.2 |
| Forge | 14.23.5.2864（RFG）- 运行期 14.23.5.2847 |
| 构建插件 | RetroFuturaGradle 1.4.9 |
| Gradle | 8.9 |
| 编译 Java | 8（Azul toolchain） |
| MCP 映射 | stable / 39 |

原 1.7.10 工程的 GTNH convention 插件（需要 GTNH Maven + Java 25 工具链）不适用于独立 1.12.2 模组，因此改用 RFG 的标准写法。

## 1.7.10 → 1.12.2 的关键改动

### 世界与维度
- `WorldProvider` 改为 1.12.2 体系：`registerWorldChunkManager()` → `init()` + `BiomeProviderSingle`；`ChunkCoordinates` → `BlockPos`；`Vec3` → `Vec3d`。
- **维度注册改为 `DimensionType`**：1.12.2 不再有 `registerProviderType`，所有个人维度共用一个动态注册的 `DimensionType`（id -100）。
- `IChunkProvider` → `IChunkGenerator`；`ExtendedBlockStorage.func_150818_a/setExtBlockMetadata` → `set(x,y,z,IBlockState)`。
- `FlatLayerInfo.func_151536_b/getFillBlockMeta` → `getLayerMaterial()` + `DimensionConfig.layerBlock/layerMeta` 辅助方法。
- **修复递归死循环**：`World.isDaytime()` 会回委托给 `provider.isDaytime()`，`World.getCelestialAngle()` 会回委托给 `provider.calculateCelestialAngle()`。provider 内改为自行计算（`vanillaCelestialAngle()`）。
- 出生平台落在 `averageGroundLevel`（空气层，不再覆盖顶层方块）。

### 专用服务器兼容
1.12.2 中大量方法标注 `@SideOnly(CLIENT)`，在专用服务器上会被剥离，调用会 `NoSuchMethodError`／`NoClassDefFoundError`：
- `Biome.getBiomeName()` → 反射读取 `biomeName` 字段（`DimensionConfig.biomeName()`）。
- `WorldProvider.getFogColor/getSkyColor/getCloudHeight/getSunBrightness/getStarBrightness` 的 `super` 调用 → 内联原版数学计算。
- 维度存档往返、NBT、网络包均在专用服务器上实测通过。

### 网络
- CodeChickenLib `PacketCustom` → Forge `SimpleNetworkWrapper`：
  - `WorldListMessage`（S→C，维度列表 + 允许方块/生物群系 + 全部维度配置）
  - `ChangeSettingsMessage`（C→S，GUI 保存）
- 玩家登录时立即下发一次维度列表（1.12.2 没有 `NetworkHandshakeEstablished` 钩子）。

### 方块与物品
- `setBlockName` → `setRegistryName` + `setTranslationKey`；`ITileEntityProvider` 保留但改用 `createNewTileEntity`。
- `IIcon`/`getIcon` 体系 → 1.12.2 模型 JSON（`blockstates` + `models/block` + `models/item`）。
- `S35PacketUpdateTileEntity` → `SPacketUpdateTileEntity`；`markDirty` 用 `notifyBlockUpdate`。
- 传送门物品改为实现 `isEntityInvulnerable`，保留“只有虚空能销毁传送门物品”的行为。
- **双层台阶**：`minecraft:double_stone_slab` 在 1.12.2 没有对应 ItemBlock（`Item.getItemFromBlock` 返回空气），`new ItemStack(block,1,meta)` 会得到空栈，导致 GUI 图标与层列表显示为空气。已加 `WBlockDropdown.displayStackFor()` 回退到外观相同的单台阶物品。
- 方块状态解析加了 `stateFor()` 兜底，元数据无法往返时退回默认状态。

### GUI
- `Tessellator.instance.startDrawingQuads` → `BufferBuilder` + `VertexFormat`。
- `GL11` 立即模式 → `GlStateManager`。
- `GuiTextField` 构造函数新增组件 id 参数；`Gui.drawRect` 语义改为右下开区间。
- `drawScreen`/`mouseClicked` 等改为 1.12.2 的 `mouseReleased`。
- 关键控件（滑块、下拉框、预览面板、双层台阶层列表）均实测可绘制与交互。

### 本地化
- 语言文件名必须小写：`en_US.lang` → `en_us.lang`，`zh_CN.lang` → `zh_cn.lang`。1.12.2 会静默丢弃含大写字母的资源路径（并不只是语言文件，所有 `assets/` 路径都受影响）。
- 方块翻译键：1.12.2 生成 `tile.<translationKey>.name`，因此键为 `tile.personal_portal.name` / `tile.personal_portal_legacy.name`。
- `pack.mcmeta` 注册 `zh_cn`，语言菜单可切换；中英文条目已对齐（各 82 条）。

## 可选联动（全部反射实现，无硬依赖）
- **AE2**：关闭陨石在个人维度的生成。
- **Thaumcraft**：按配置写入 `dimensionBlacklist`。
- **Natura**：通过 IMC 下发世界生成位掩码。
- **GalaxySpace / Botania / Galacticraft** 天空渲染器：按类名反射加载，缺失时自动跳过。

因此 `dependencies` 仅声明 `after:`，不强制安装任何模组。

## 功能清单（与 1.7.10 版一致）
- 个人维度传送门方块（含 4 个 UtilityWorlds 迁移方块与旧存档迁移）
- 自定义天空颜色 / 星空亮度 / 天空类型 / 云 / 天气 / 昼夜循环
- 自定义地形层、生物群系、边界墙、道路间隔、中心标记、全表面层应用
- GUI 编辑器（两页：视觉 + 地形生成），含方块选择下拉框与实时预览
- 命令：`ls` / `where` / `tpx` / `give-portal` / `allow-worldgen-change` / `reload-config`
- 服务端权限校验（快捷破坏事件）、配置白名单、维度元数据持久化

## 已知限制
- 天空类型 `BARNADA_C` / `GARDEN_OF_GLASS` / `OUTER_SPACE` 依赖对应 1.7.10 模组的类名，1.12.2 下这些模组类名不同，会回退为原版天空（`END` 类型自带实现，可用）。
- UtilityWorlds 存档迁移逻辑保留，但 UtilityWorlds 本身是 1.7.10 模组；此处仅用于从旧存档目录恢复。

## GUI 与资源的后续修复（实测记录）

以下问题都经过实际运行验证，并记录根因以免回归：

| 现象 | 根因 | 修复 |
| --- | --- | --- |
| 水方块在选择器/层列表无图标 | 1.12.2 中 Blocks.WATER 没有 ItemBlock，Item.getItemFromBlock 返回 Items.AIR | WBlockDropdown.displayStackFor 用 Items.WATER_BUCKET 作为水的图标 |
| 双层台阶图标显示空气 | minecraft:double_stone_slab 也没有 ItemBlock | 回退到 Blocks.STONE_SLAB（同贴图） |
| 水面预览不是蓝色 | 水面是流体，BlockModelShapes.getTexture 会走 missing model | 流体直接使用材质色（水 #3F76E4 / 岩浆 #D45B12），再以 alpha 合成到下层地形色上 |
| 物品栏传送门显示黑紫 | blockstate 变体名必须为 normal（ModelResourceLocation 会把空变体名规范成 normal） | blockstate 使用 "normal" 变体；models/item 使用独立立方体模型并显式指定 UV |
| 传送门方块纹理 | 客户端 jar 中确实存在 portal.png、obsidian.png、enchanting_table_bottom.png | 方块模型：顶面 portal、侧面 obsidian、底面 enchanting_table_bottom |
| 重新进入世界后书不渲染 | TESR 默认渲染包围盒由碰撞箱推导（高 0.75），书悬浮且外倾会被视锥剔除 | PortalTileEntity.getRenderBoundingBox() 扩大为 y-0.25 至 y+1.75 |
| 页面过长 | 单页控件过多 | 改为固定高度面板 + 滚轮滚动（glScissor 裁剪） |
| 滚轮滚动到末尾有空白行 | contentHeight 重复叠加 +22/+26/+12 | 用最底部控件的 y+height 计算，且不在 drawScreen 中累加 |
| 中心标记那一行无法操作 | 完成/取消按钮压在中心标记行上方，点击被下拉框抢走 | Save/Cancel 放在最底部控件下方 |
| 下拉框位置与点击不符 | 触发坐标是内容空间，点击是屏幕空间 | 统一用 Widget.getAbsX/getAbsY 加滚动偏移换算 |
| 悬浮提示跑到指针很下方 | 提示框在嵌套控件的局部坐标系里绘制并做屏幕钳制 | 改为先排队、最后在 GUI 原点统一绘制（Widget.queueTooltip / drawQueuedTooltip） |
| 滚轮卡住不动 | 下拉面板/预设行到达极限后仍吞掉滚轮事件 | 只有真正滚动成功才消费事件，否则交给页面 |
| 层列表每帧重建控件 | regeneratePresetEditor 在 drawScreen 里无条件调用 | 改为按层栈签名变化才重建 |

## 两个顽固渲染问题的最终根因（已实测确认）

### 1. 物品栏传送门显示黑紫

**根因**：工程里从未注册 `ModelRegistryEvent`。1.12.2 的 `ItemModelMesher` 是一张显式查找表，Forge 不会为模组物品自动填充；查不到时 `getItemModel` 返回 `null`，渲染阶段静默回退到 `ModelManager.getMissingModel()`（黑紫方块），**不打印任何日志**——所以模型全部加载成功、`Exception loading model` 为 0，图标却依然是黑紫。

**修复**：`client/ModelRegistration.java` 在 `ModelRegistryEvent` 中为 4 个传送门物品调用 `ModelLoader.setCustomModelResourceLocation(item, 0, new ModelResourceLocation("personalspace:<name>", "inventory"))`。该调用同时完成 mesher 登记与烘焙请求。

### 2. 书模型重新进入世界后不渲染

**根因**：客户端区块加载的时序问题：

- `Chunk.read()` 反序列化时**不会**根据 NBT 创建 TileEntity；
- `RenderChunk` 收集 TESR 时使用 `Chunk.EnumCreateEntityType.CHECK`（`ChunkCache` 只透传，永不创建）；
- TileEntity 稍后才由 `NetHandlerPlayClient.handleChunkData` 创建，但此时区块已烘焙完成，且没有任何逻辑再触发重编译；
- 于是该 TE 从未进入 `CompiledChunk.tileEntities`，非全局渲染器被永久丢弃。而“刚摆放”时 TE 由 `Chunk.setBlockState` 同步创建，所以能正常渲染。

**修复**：`RenderPortal` 覆写 `isGlobalRenderer(...) -> true`，改走 `RenderGlobal.setTileEntities`（每帧重新收集并做视锥判定），彻底绕开编译时序。同时保留 `getRenderBoundingBox()` 扩大范围（全局渲染器仍需它做视锥剔除）。

### 3. 物品显示为 2D 而非 3D 缩略图

**根因**：物品模型自带 `elements` 但缺少标准 `display` 变换，被当作平面图标渲染。

**修复**：方块模型改为 `"parent": "block/block"`（继承原版标准 `display` 变换），物品模型只写 `{"parent": "personalspace:block/personal_portal"}`——这正是原版 3D 方块物品（如 `models/item/furnace.json`）的标准写法。

### 排查经验

- `minecraft:blocks/portal` 是 **16×512 动画贴图**（`portal.png.mcmeta` 内容为 `{"animation": {}}`，32 帧）。方块模型可用，物品模型用静态贴图更稳。
- 定位物品模型问题必须加 `-Dforge.verboseMissingModelLogging=true`，否则 mesher 的静默回退不会留下任何日志。
- PowerShell 的字符串替换在此工程里多次失效或损坏中文，改文件内容应优先用编辑工具或以 UTF-8 显式写入。

