# 诡厄朋克 · GoetyPunk

**整合包 0.6.3　·　内置诡厄动力 1.11.10**

Minecraft Java 版 1.20.1　·　Forge 47.4.20　·　Java 17

在诡厄朋克里，灵魂能带动传动杆，传送带上能造出一颗跳动的铁皮心脏。你可以跟着任务书学诡厄巫法，搭一座自动装配机兵的工坊，也可以约上朋友去地下的落日铸庭，和逆刻先王下两盘棋。吃下的棋子会在棋局结束后替你作战。

[本版发布页](https://github.com/goetypunk/goetypunk/releases/tag/v0.6.3)　·　[整合包更新记录](goetypunk/CHANGELOG.md)　·　[诡厄动力玩法与构建](sinistergears/README.md)

## 下载与安装

想玩整合包，选表格前两项中的一份即可。两份内容相同，都已包含诡厄动力，均不附带启动器。

| 用途 | 下载 |
| --- | --- |
| 用 PCL 导入整合包 | [GoetyPunk-0.6.3-PCL.zip](https://github.com/goetypunk/goetypunk/releases/download/v0.6.3/GoetyPunk-0.6.3-PCL.zip) |
| 用支持 Modrinth 整合包的启动器导入 | [GoetyPunk-0.6.3.mrpack](https://github.com/goetypunk/goetypunk/releases/download/v0.6.3/GoetyPunk-0.6.3.mrpack) |
| 单独安装诡厄动力 | [sinistergears-1.20.1-1.11.10.jar](https://github.com/goetypunk/goetypunk/releases/download/v0.6.3/sinistergears-1.20.1-1.11.10.jar) |
| 诡厄动力完整包，含模组、离线手册、图纸和模型 | [SinisterGears-1.11.10-full.zip](https://github.com/goetypunk/goetypunk/releases/download/v0.6.3/SinisterGears-1.11.10-full.zip) |
| 诡厄动力源码 | [SinisterGears-1.11.10-source.zip](https://github.com/goetypunk/goetypunk/releases/download/v0.6.3/SinisterGears-1.11.10-source.zip) |
| 核对下载文件的 SHA-256 | [SHA256SUMS.txt](https://github.com/goetypunk/goetypunk/releases/download/v0.6.3/SHA256SUMS.txt) |

**导入整合包**　在已安装的 PCL 中选择「安装整合包」，直接选上面的 PCL 压缩包，无需解压。首次安装需要联网下载清单里的依赖。升级前请备份存档。

**单装模组**　在 Forge 实例中装好机械动力 6.0.8、诡厄巫法 2.5、帕秋莉手册、Curios 和各自的前置，再把诡厄动力的 JAR 放入 `mods`。多人游戏的客户端与服务端要用同一版本。更新时移出旧 JAR，每个实例只留一份诡厄动力。

## 移动工厂和吴家村

**整合包 0.6.3** 内置机械动力航空学 GP3。修复了物理组装时传动轴断裂、铁皮心脏在载具上误判装配位置和暮色森林余烬熔炉停工的问题。手里拿着物理手杖时，右击可以操作机器，潜行右击可以拖拽。已经掉落的轴需要重新装上。

[移动工厂实测](goetypunk/验证记录-0.6.3.md)　·　[试飞截图](goetypunk/tests/records/0.6.3/AeroQA-430284ad-peak.png)

从 0.5.6 升级的玩家还可以去末地 X=300000、Z=300000 附近寻找吴家村。村里的橘猫老吴会带路。旧存档需要开启结构生成，并且目标区块尚未生成。

## 特斯拉法杖与齿轮法术

![特斯拉法杖与铜线圈](sinistergears/实景/escapement.png)

把黑暗魔杖放在传送带或置物台上，让机械手依次装上一个精密构件、两枚缚魂齿轮、两张黄铜板和一个暮钟擒纵器。每次装一件，一轮就能做完。原杖的名字、附魔和聚晶会保留。旧存档的擒纵魔杖会自动改名为特斯拉法杖。

主手持有时，攻击伤害为 4，攻击速度为 1.6。六种聚晶归入齿轮流派，铜羽报丧鸦和六种机兵也有了独立的齿轮仆从类型。

| 聚晶 | 普通魔杖 | 特斯拉法杖 |
| --- | --- | --- |
| 铜羽 | 指定容器和拾取半径 8 格 | 12 格 |
| 飞轮 | 基础伤害 6 点 | 8 点 |
| 极性 | 基础范围 8 格 | 10 格 |
| 王印 | 战车 24 点，主教 20 点 | 战车 30 点，主教 25 点 |
| 易位 | 双方获得 3 秒抗性提升 III | 双方获得 5 秒抗性提升 III 和速度 II |
| 禁卫 | 3 枚棋兵，持续 12 秒 | 4 枚棋兵，持续 16 秒 |

击败逆刻先王可以获得**先王刻印**。把刻印和空法术聚晶放在工作台上，再添缚魂齿轮和精密构件可做王印，添黄铜手部零件和烈焰棒可做易位，添黄铜板和铁皮心脏可做禁卫。

**王印**可瞄准 45 格内的生物或方块，潜行时改为以自身为中心。蓄力一秒，落点锁在生物脚下或方块顶面。1.2 秒后战车攻击十字，一秒后主教攻击斜线。普通动物也会受伤，施法者、队友、亲善之书登记的玩家和已驯服宠物免伤。**易位**仍能与 24 格内自己的常驻机兵交换位置。

| 战车封十字 | 主教封斜线 |
| --- | --- |
| ![战车](sinistergears/实景/tesla-rook.png) | ![主教](sinistergears/实景/tesla-bishop.png) |

[主手属性](sinistergears/实景/tesla-tooltip.png)　·　[聚晶类型](sinistergears/实景/gear-focus.png)　·　[法杖实测](goetypunk/验证记录-0.6.2.md)

## 落日铸庭与多人观棋

用预言仪式找到落日铸庭。非和平难度下，走近棋盘北面沉睡的先王就能唤醒他。最先触发挑战的人执白，开场和半血时的两盘棋都由他落子。同行者可以随时进出观棋界面，各自调整镜头。

| 操作 | 诡厄朋克整合包 | 诡厄动力独立版 |
| --- | --- | --- |
| 在铸庭内观棋 | 分号键 | G |
| 退出观棋 | Esc | Esc |
| 开场或半血过场中，未打开棋盘时同意跳过 | Shift + 分号键 | Shift + G |

打开棋盘后，右击就能投票。场内所有存活且不处于旁观模式的玩家都同意，过场才会提前结束。滚轮调整视角远近，按下中键复位。

| [观棋视角](sinistergears/实景/watch-view.png) | [先王重斩](sinistergears/实景/vigil-cleave.png) |
| --- | --- |
| ![从上方观看对局](sinistergears/实景/watch-view.png) | ![逆刻先王挥剑震起地面方块](sinistergears/实景/vigil-cleave.png) |

进入铸庭可达成「长眠之地」。击败先王时，在场的执棋人和实际造成过伤害的参战者可达成「王座再空」。

想再战，拿铁皮心脏右击先王留下的空冠。

## 从工坊到铁皮王庭

打开帕秋莉《夜班簿》，按当前实例的配方制作摄魂车床与缄魂匣。把缚魂齿轮、红石粉和丧钟薄板依次装到精密构件上，冲压成铁皮心脏。

废弃抽水站、废弃锅炉厂和断梭纺机塔的物资桶里分别有不祥黑骑、亵渎主教和灵魂战车的制作蓝图。每桶还有 **10%** 的概率多一张诅咒机兵蓝图。守卫只掉 1 至 3 枚诅咒金属锭。铁面皇后和虚伪国王的蓝图只由逆刻先王掉落。右击阅读蓝图，潜行时空手右击心脏切换投影。搭好结构后，用活力核心右击心脏就能唤醒机兵，也可以交给缠魂机械手代劳。

[夜班工坊指南](sinistergears/夜班工坊指南.md)　·　[分层搭建图](sinistergears/王庭结构图纸.md)　·　[机械动力图纸](sinistergears/schematics)

## 开发目录

- [goetypunk/src](goetypunk/src) 存放整合包清单、配置、资源、KubeJS 适配与图纸。版本号以 `modrinth.index.json` 中的 `versionId` 为准。
- [sinistergears](sinistergears) 是诡厄动力的 Forge 工程，附有 [Blockbench 工程](sinistergears/artwork)和[美术工具](sinistergears/tools)。模组和整合包分别编号。其他模组和素材保留各自的授权条件。

在仓库根目录执行 `python goetypunk/build.py`，可按当前版本重打整合包。脚本读取 `goetypunk/src`，在 `dist/goetypunk/` 生成 ZIP 和 MRPACK。同版本重新打包时，如果内容有变，原文件会保存在 `dist/goetypunk/历史版本/`。

如果改了诡厄动力，按[模组构建说明](sinistergears/README.md)生成 JAR，更新 `goetypunk/src/overrides/mods` 中的对应文件，再打包。
