# 诡厄动力 · Sinister Gears

这是一个面向 Minecraft Java 1.20.1 的 Forge 附属模组。将机械动力的应力网络、加工配方和序列装配接入诡厄巫法的灵魂、注入器、仆从与施法系统。

当前版本为 **1.2.1 · 铁皮王庭**。玩家请先读[夜班工坊指南](夜班工坊指南.md)，也可直接打开[交互图鉴](铁皮王庭搭建手册.html)或[王庭结构图纸](王庭结构图纸.md)。单独安装时只把 `sinistergears-1.20.1-1.2.1.jar` 与原模组和前置放入 mods。可选的六张骨架蓝图和一张双线工坊蓝图放入实例的 schematics 目录。诡厄朋克 0.1.3 已带模组、蓝图和配套数据。

## 面具之下

- 主手空着，站立右击自己的国王或皇后，或无主的两种机兵，即可摘下面具或戴回。存档中的 `MaskRemoved` 只记录摘戴选择，残面和完整面具仍按当前生命值切换。参见[三种外观对照](gallery/王庭面具.png)。
- [皇后的双手剑斜斩](gallery/皇后重斩.gif)采用 28 刻动作，命中在第 13 刻。静立时剑尖朝下，行进时由左手托剑、右手松指翻腕，在护手下方正握。挥砍以正握起手，收剑后继续戒备。脚步和腰身先启动，双肘与手腕按固定握距求解。高低差过大、剑路受阻或挥空时会寻找可用射角。
- 国王宽 1.625 格、高 3.125 格。`KingEscapeGoal` 在实际受伤后优先避险，平时由 `KingRetreatGoal` 处理可见敌人。受伤不会改变玩家指令和王令计时。

## 构建

使用 Java 17 JDK 和项目中的 Gradle 8.8 Wrapper。构建目标为 Forge 47.3.0，游戏验证环境为 Forge 47.4.20。

1. 准备 `libs/goety-2.5.61.1.jar`、`libs/curios-forge-5.14.1+1.20.1.jar` 和 `libs/Patchouli-1.20.1-85-FORGE.jar`。三者是运行时发行文件。文件名前如果有启动器附加的汉字标签，请去掉。源码包不附带第三方模组。
2. Create 6.0.8-289、Flywheel 1.0.5、Ponder 1.0.91、Registrate MC1.20-1.3.3 由 Gradle 解析。首次构建需要访问 Gradle、Forge 和对应 Maven 仓库。也可把 `Registrate-MC1.20-1.3.3.jar` 放进 `libs`。本机开发工作区在没有 `libs` 时使用旁边隔离测试目录中的依赖。
3. 运行 `./gradlew build`，Windows PowerShell 可用 `.\gradlew.bat build`。使用 `build/libs` 下经 reobf 处理过的 `sinistergears-*.jar`。在项目根目录运行 `python tools/verify.py` 检查成品内容。

## 代码与素材

- `src/main/java/dev/sinistergears` 包含注册、仆从 AI、骨架动画、聚晶、车床、匣子、护目镜提示和九个思索场景。六种王庭仆从共用战斗逻辑和维修系统。属性与维修用料在 `CourtPiece.java`，盾牌和战车扫过的碰撞区域在 `CourtServant.java`，变距跃击与骑乘在 `KnightServant.java`，皇后的横扫、禁锢与解锁在 `QueenServant.java` 和 `ChestLockEvents.java`，国王的撤退寻路在 `KingRetreatGoal.java`。
- `src/main/resources` 包含完整可直接打包的资源。工具脚本仅用于重新生成素材。修改 JSON 或贴图后，请避免用旧脚本覆盖手改结果。
- `artwork` 包含 26 份带纹理的 Blockbench 工程，含六种仆从的基础模型与 `battle_wear` 中的 12 份受损模型。它们保存骨架、方块与 UV。游戏中的步态、斩击、车轮、心跳、装甲开合和王令动作由 Java 按实时状态驱动。心脏的泵体与外壳分开渲染。
- 剑招关键帧在 `tools/swordplay.py`，国王和皇后的弧面面具、皇后的双手握剑及胸门在 `royal.py`，袍服和经书在 `vestments.py`，发条待机、关节驱动和机体解体在 `clockwork.py`。执行 `python tools/court.py` 生成带 `clips` 的骨架 JSON，`CourtMotion.java`、`manual_model.js` 和 `court_preview.py` 读取同一份帧表。剑刃与护手随拳转动。修改骨架或动作后应同步运行 `python tools/manual.py` 重建离线图鉴。
- 执行 `python tools/blades.py --check`，按子帧采样兵、骑两把剑的刃口与剑尖速度夹角、剑尖离地高度和头盔间隙。去掉 `--check` 参数生成[黑骑半速动作图](gallery/不祥黑骑剑术.gif)，换成 `--soldier` 生成[机兵剑盾动作图](gallery/诅咒机兵剑盾.gif)。青线为图中叠加的剑尖轨迹。`python tools/posecheck.py` 还会检查落点、权杖与长袍的间隙、经书朝向、双手握距、死亡后的离地高度等。`python tools/ceremony.py` 使用同一组游戏模型生成[面具特写](gallery/王庭面具.png)、[主教与皇后的动作图](gallery/主教与皇后.gif)和[散架动画](gallery/机兵散架.gif)。
- `data/sinistergears/court/formations.json` 位于主资源目录，按正面至背面、每排从上到下存放骨架。服务器与客户端读取 JAR 内这份数据。每个 H 都是唯一的心脏，W 是带方块实体的机械动力小齿轮，空位写作句点。修改图纸后要重新生成思索、蓝图和手册，并同步两端的 JAR。
- 以 Python 3.10+ 配合 Pillow 和 NumPy，在项目目录执行 `python tools/脚本名.py`。数据脚本为 `data.py`，方块、物品和生物由 `machinery.py`、`sprites.py`、`corvid.py`、`court_blocks.py` 和 `court.py` 生成。中英译文由 `court_lang.py` 追加。帕秋莉手册《夜班簿》的配图和正文分别由 `ledger_art.py` 和 `ledger.py` 生成。若只改图纸，依次执行 `thinking_structures.py`、`blueprints.py`、`ledger.py`、`manual.py`。双线工坊用 `duplex.py` 重建，手册还会读取 gallery 下的三张工坊实机图。画册生成器 `gallery.py` 使用系统字体，可借助 `COURT_FONT_TITLE`、`COURT_FONT_CN`、`COURT_FONT_ROMAN`、`COURT_FONT_SERIF` 指定字体文件。编译模组无需重新生成资源。
- 诡厄朋克使用独立的同名配方覆盖。执行 `python tools/pack_addon.py build/pack-overrides` 可在本地重建配套的 3 个仪式、中英文各 3 份《夜班簿》条目以及 7 份蓝图。整包适配为机器与机械手换用仪式页，另增缠魂曲柄说明。主模组自带其余条目。覆盖层依赖原包的缠魂曲柄和 KubeJS。只使用独立版时保留工作台路线即可。
- 新增材料时可沿用 `goety:cursed_infuser_recipes` 和 `goety:soul_absorber_recipes` 两种原生数据包配方。车床支持的输入必须可堆叠、没有额外标签，阴咒配方要求安装暮钟擒纵器。以原始烹饪时间与 20 的较大值为基准，每 10 tick 收取 1 SE，向上取整。升级减免为基础消耗除以 3 向下取整。

## 集成测试

快速检查本版内容可在隔离实例加上 `-Dsg.integrationTest=true -Dsg.rideOnly=true -Dsg.crownOnly=true`。额外加 `-Dsg.crownSequence=true` 按游戏刻截图。核对 `SG RIDE ROYAL PASS` 和 `SG TEST END []`。该组覆盖客户端面具同步、修理与旧存档、斜斩命中时刻、两种高低差、矮墙与整墙、挥空后的射击、窒息、火焰、浅水和两格宽的通道。`python tools/cleave.py` 生成半速演示，青线标示剑尖经过的位置。

`ServantEgg` 继承诡厄巫法的 `ServantSpawnEggItem`。七枚蛋可在刷怪蛋栏、诡厄动力栏和命令中取得，例如 `/give @s sinistergears:soul_chariot_spawn_egg`。普通右击放出无主中立生物，潜行右击绑定给玩家。达到王庭数量上限时阻止新的绑定，普通放置照常。`EggTest` 覆盖两种操作、王后名额和两个创造栏。`tools/eggs.py` 生成[七枚蛋的物品图](gallery/王庭刷怪蛋.png)。测试物品没有生存配方，且不收录进游戏手册。

`src/probe` 是独立的本地测试模组，默认不参与发布构建。`./gradlew -Psgtests jar probeJar` 会额外生成 `sgtest-1.2.1.jar`。只在独立的空白 Forge 客户端实例中将它和正式模组一起加载。把七个蓝图文件各复制一份到测试实例的 `schematics/uploaded/sg_probe/`，模拟蓝图桌完成上传后的状态。设置 JVM 参数 `-Dsg.integrationTest=true` 后，测试程序会从标题画面自动创建测试世界、放置机器、改变测试玩家状态、验证原生配方和法术、召鸦收货、执行思索场景、截图并关闭客户端。整包试验另加 `-Dsg.packTest=true`，中英文均可，额外验证整包《夜班簿》的条目替换和三个实际祭坛。单装版核对 5 个分类、23 个条目、102 页，整合包版核对 5 个分类、24 个条目、104 页。请勿在日常游戏实例中启用测试模组。

控制台应以 `SG TEST END []` 收尾。检查九个 `SG PONDER PASS`、六个 `SG PRINT PASS`、`SG COURT FACTORY PASS`、双线工坊的 SG DUPLEX BUILD PASS 与 SG DUPLEX OUTPUT PASS、六次武器命中、三种王令、六组维修结果以及原有车床、储魂、聚晶和报丧鸦测试。《夜班簿》会通过帕秋莉 API 打开每一对页面，检查 `SG LEDGER PASS`、`SG LEDGER ITEM PASS` 以及 51 或 52 条 `SG LEDGER OPEN PASS`。整包另查 3 个 `SG ALTAR PASS` 和 `SG RIDE PARTIES PASS`。

新增的 `SG RIDE` 组会验证实心碰撞、格挡和补盾、自然索敌、跳劈轨迹与命中时刻、低顶与闪避、主人骑乘、移动输入、护主挥砍和下马。后半程覆盖 5 格起跳门槛、范围命中与友军、胸门收押及实体重载、国王遇敌绕障、主教施法、六种散架动作和战车的沿途伤害、越过存活或阵亡目标、遇墙与断崖提前刹车。只跑这组可加 `-Dsg.rideOnly=true`。额外加 `-Dsg.royalOnly=true` 可以单跑后半程。`-Dsg.chargeSequence=true` 会按游戏刻采集战车自然索敌和斜向击飞的实机画面。保留游戏目录下的控制台日志与原始截图，使用 `python tools/capture_charge.py 路径/控制台.log` 编码[穿阵演示](gallery/灵魂战车冲阵.gif)和[击飞演示](gallery/车头击飞实测.gif)。完整试验结束时测试程序会将三匹展示黑骑恢复到满血、2/3 和 1/3 三个基准点，排除随机王令带来的回血影响。完整试验保存的测试世界可以复制到隔离实例的 `saves/CourtRestore`，配合 `-Dsg.restoreTest=true` 重开，另加 `-Dsg.guardRestore=true` 验证新版世界中的缺损盾牌。重开试验会消耗战车骨架，请用副本。

整包试验默认使用测试种子 `-6496810539460368406`，让两种语言在相同的开阔场地运行。可用 `-Dsg.testSeed=数字` 覆盖。随机种子的空中建筑可能占据 Y=242 的测试台，导致实验用生物窒息或工位被遮挡。该选项仅供独立测试模组使用，不改变正式模组的世界生成。

## 战车接触判定

`ChariotFactions` 只判断战车冲锋时能撞伤的单位。主人、同队单位、友方仆从与宠物受保护。使用整合包时还通过可选的 FTB Teams、Open Parties and Claims 接口查询玩家与宠物主人的即时队伍，独立版无需这两项前置。车身按每刻实际经过的轨迹逐段检测，按实体 UUID 去重。平地静止目标的冲量大小为 `1.07 × (1 − 击退抗性)`，车头正中仰角 39°，边缘 16°，水平方向向左右外偏最多 75°。`ChariotTest` 用不带寻路目标的生物保留重力测试腾空高度，另有自然索敌与真实队伍保护用例。

## 验证范围

测试使用本地的 Forge 客户端和内置服务器。生产线分两组测试。置物台组由测试程序通过物品接口在各站间转运工件。双线工坊组由蓝图加农炮实搭，测试程序只接外侧动力轴并往原料桶装料，余下工作全部由两条传送带、漏斗、机械手和冲压机完成。蓝图加农炮使用火药和装有相应材料的木桶。法术测试经黑暗魔杖插槽物品解析后调用施法结果。验证记录和关键控制台摘录随发布包提供。尚未覆盖独立服务器、玩家既有世界及所有附魔和领地配置。

