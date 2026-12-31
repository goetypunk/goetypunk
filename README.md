# 诡厄朋克 · GoetyPunk

**整合包 0.5.6　·　内置诡厄动力 1.11.6**

Minecraft Java 版 1.20.1　·　Forge 47.4.20　·　Java 17

在诡厄朋克里，灵魂能带动传动杆，传送带上能造出一颗跳动的铁皮心脏。你可以跟着任务书学诡厄巫法，搭一座自动装配机兵的工坊，也可以约上朋友去地下的落日铸庭，和逆刻先王下两盘棋。吃下的棋子会在棋局结束后替你作战。

[本版发布页](https://github.com/goetypunk/goetypunk/releases/tag/v0.5.6)　·　[整合包更新记录](goetypunk/CHANGELOG.md)　·　[诡厄动力玩法与构建](sinistergears/README.md)

## 下载与安装

想玩整合包，选表格前两项中的一份即可。两份内容相同，都已包含诡厄动力，均不附带启动器。

| 用途 | 下载 |
| --- | --- |
| 用 PCL 导入整合包 | [GoetyPunk-0.5.6-PCL.zip](https://github.com/goetypunk/goetypunk/releases/download/v0.5.6/GoetyPunk-0.5.6-PCL.zip) |
| 用支持 Modrinth 整合包的启动器导入 | [GoetyPunk-0.5.6.mrpack](https://github.com/goetypunk/goetypunk/releases/download/v0.5.6/GoetyPunk-0.5.6.mrpack) |
| 单独安装诡厄动力 | [sinistergears-1.20.1-1.11.6.jar](https://github.com/goetypunk/goetypunk/releases/download/v0.5.6/sinistergears-1.20.1-1.11.6.jar) |
| 诡厄动力完整包，含模组、离线手册、图纸和模型 | [SinisterGears-1.11.6-full.zip](https://github.com/goetypunk/goetypunk/releases/download/v0.5.6/SinisterGears-1.11.6-full.zip) |
| 诡厄动力源码 | [SinisterGears-1.11.6-source.zip](https://github.com/goetypunk/goetypunk/releases/download/v0.5.6/SinisterGears-1.11.6-source.zip) |
| 核对下载文件的 SHA-256 | [SHA256SUMS.txt](https://github.com/goetypunk/goetypunk/releases/download/v0.5.6/SHA256SUMS.txt) |

**导入整合包**　在已安装的 PCL 中选择「安装整合包」，直接选上面的 PCL 压缩包，无需解压。首次安装需要联网下载清单里的依赖。升级前请备份存档。

**单装模组**　在 Forge 实例中装好机械动力 6.0.8、诡厄巫法 2.5、帕秋莉手册、Curios 和各自的前置，再把诡厄动力的 JAR 放入 `mods`。多人游戏的客户端与服务端要用同一版本。更新时移出旧 JAR，每个实例只留一份诡厄动力。

## 先王刻印与三种聚晶

![先王刻印、王印聚晶、易位聚晶与禁卫聚晶](sinistergears/实景/royal-icons.png)

击败逆刻先王可以获得一枚**先王刻印**。旧存档的逆刻王印也会变成刻印。它是合成材料，拿在手里右击没有效果。在工作台放入一枚刻印、一枚空法术聚晶，添上两件配料即可合成，摆放顺序不限。

| 聚晶 | 配料 | 装入法杖后 |
| --- | --- | --- |
| 王印 | 缚魂齿轮、精密构件 | 施放先王二阶段的王令。瞄准 24 格内的生物或方块，潜行施法则以自身为中心。 |
| 易位 | 黄铜手部零件、烈焰棒 | 与 24 格内自己的常驻机兵交换位置，双方获得 3 秒抗性提升 III。 |
| 禁卫 | 黄铜板、铁皮心脏 | 三枚棋兵守护 12 秒，每枚能挡一次近战或弹射物攻击。 |

**王令**无需棋盘。蓄力一秒，落点锁在生物脚下或方块顶面。1.2 秒后，主教沿两条斜线造成 20 点伤害。再过一秒，战车沿十字造成 24 点伤害。普通动物也会受伤。施法者、队友、亲善之书登记的玩家和已驯服宠物免伤，玩家之间的伤害遵循服务器的 PvP 设置。

| 主教封斜线 | 战车封十字 |
| --- | --- |
| ![主教](sinistergears/实景/edict-bishop.png) | ![战车](sinistergears/实景/edict-rook.png) |

[聚晶和蓝图实测记录](goetypunk/验证记录-0.5.6.md)　·　[禁卫实景](sinistergears/实景/royal-guard.png)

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
