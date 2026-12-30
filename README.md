# 诡厄朋克 · GoetyPunk

**Minecraft Java 1.20.1　·　Forge 47.4.20　·　Java 17**

## 诡厄动力独立版 1.9.0 · 空冠之下

[模组下载](https://github.com/goetypunk/goetypunk/releases/download/sinistergears-v1.9.0/sinistergears-1.20.1-1.9.0.jar)　·　[发布说明与完整包](https://github.com/goetypunk/goetypunk/releases/tag/sinistergears-v1.9.0)　·　[安装与玩法](sinistergears/从这里开始.md)　·　[实机记录](sinistergears/验证记录.md)

前往落日铸庭，穿过六间随葬墓室，走近黑方半场沉睡的逆刻先王。每次将杀都能赢得一名临时国王。战胜先王后，持铁皮心脏右击它留下的空冠即可重战。

![先王的两阶段生命条](sinistergears/gallery/先王生命条.png)

本次只更新独立模组。下方整合包 0.1.3 仍内置诡厄动力 1.2.1。升级旧世界前请备份存档，新版生存模式需要阅读对应蓝图才能唤醒机兵。

## 诡厄朋克 0.1.3

[下载诡厄朋克 0.1.3 和诡厄动力 1.2.1](https://github.com/goetypunk/goetypunk/releases/tag/v0.1.3)　·　[更新记录](goetypunk/CHANGELOG.md)　·　[夜班工坊指南](sinistergears/夜班工坊指南.md)　·　[分层图纸](sinistergears/王庭结构图纸.md)

![铁皮王庭六种机兵](sinistergears/gallery/铁皮王庭.png)

## 选一份安装包

在发布页的 **Assets** 中选择对应文件。

| 用途 | 文件 |
| --- | --- |
| 用已安装的 PCL 直接导入 | [GoetyPunk-0.1.3-PCL.zip](https://github.com/goetypunk/goetypunk/releases/download/v0.1.3/GoetyPunk-0.1.3-PCL.zip) |
| 用支持 Modrinth 整合包的启动器导入 | [GoetyPunk-0.1.3.mrpack](https://github.com/goetypunk/goetypunk/releases/download/v0.1.3/GoetyPunk-0.1.3.mrpack) |
| 已有机械动力和诡厄巫法，只装附属模组 | [sinistergears-1.20.1-1.2.1.jar](https://github.com/goetypunk/goetypunk/releases/download/v0.1.3/sinistergears-1.20.1-1.2.1.jar) |
| 离线旋转模型、演示动作、计算材料和下载蓝图 | [铁皮王庭搭建手册](https://github.com/goetypunk/goetypunk/releases/download/v0.1.3/SinisterGears-1.2.1-handbook.html) |

ZIP 和 MRPACK 内容相同，均不含启动器。用已安装的 PCL 选择「安装整合包」，直接选择下载的 ZIP 或 MRPACK，无需解压。整合包已经带有诡厄动力、七份蓝图和配方适配。首次导入需要联网下载清单依赖。GitHub 自动生成的 **Source code** 压缩包用于开发。

单装模组需要机械动力、诡厄巫法、Curios 和帕秋莉手册等前置。客户端与服务端使用相同的 JAR。另将 [schematics](sinistergears/schematics) 下的七份文件放入实例的同名目录。

升级前请先备份存档。从 0.1.2 升级可沿用现有七张蓝图。手动更新时请移走诡厄动力 1.2.0 再放入 1.2.1。

## 面具之下

主手空着，站立右击自己的国王或皇后即可摘下面具，再次右击戴回。无主单位也可操作。重伤时戴回的仍是残面，维修与存档不会重置摘戴选择。

![王后完好、残损与摘下面具的外观](sinistergears/gallery/王庭面具.png)

皇后静立时垂剑，开始移动或接敌时左手托剑，右手翻腕正握。踏步转胯斜斩后仍以正手戒备。目标在高台上、追近受阻或挥空时，她会寻找远射角度。国王能躲避射手，着火寻找浅水，窒息时尝试挤出空隙。王座旁请留下宽两格、高四格的出口。

![皇后双手重斩的半速演示](sinistergears/gallery/皇后重斩.gif)

## 从第一颗心脏开始

1. 用书、机械动力的小齿轮和骨粉合成帕秋莉《夜班簿》。翻开第一章，按本实例的配方制作摄魂车床与缄魂匣。
2. 给车床接上动力，向匣子补充灵魂。把诅咒金属锭加工成丧钟薄板，再将空腔齿轮加工成缚魂齿轮。
3. 把缚魂齿轮、红石和丧钟薄板依次装到精密构件上，最后冲压成铁皮心脏。保留第一颗活力核心作为母模，另一条传送带可持续生产新核心。
4. 空手潜行右击心脏选择图纸，普通空手右击转向，拿《夜班簿》右击检查缺口。放齐材料后，用活力核心右击铁皮心脏。自动生产时可让缠魂机械手代为唤醒。

## 铁皮王庭

黑骑按敌人位置调整起跳距离，落地范围劈砍。皇后使用双手剑横扫，还能将非首领敌人锁在胸腔内。战车越过目标，沿途撞飞主人阵营外的生物。无阵营的村民和牲畜也会受伤。

![王庭机兵损伤](sinistergears/gallery/装甲损伤.png)

**创造模式测试**　七枚仆从刷怪蛋沿用诡厄巫法的操作。普通右击生成无主中立生物，潜行右击生成自己的仆从。中立单位不计入玩家名额。可以用 `/give @s sinistergears:soul_chariot_spawn_egg` 取得战车刷怪蛋。

![王庭刷怪蛋](sinistergears/gallery/王庭刷怪蛋.png)

## 开发目录

- [goetypunk/src](goetypunk/src) 保存整合包清单、配置、资源、KubeJS 适配与图纸。清单的 `versionId` 是整合包版本。
- [sinistergears](sinistergears) 是诡厄动力的 Forge 工程。参见[构建与测试说明](sinistergears/README.md)、[Blockbench 工程](sinistergears/artwork)及[美术工具](sinistergears/tools)。
- 诡厄动力与整合包单独编号。原包内其他模组和素材保留各自的授权条件。

### 从团队仓库重打整合包

在 `main` 分支的仓库根目录执行 `python goetypunk/build.py`。打包脚本直接读取 `goetypunk/src`，无需原始 ZIP 或启动器。脚本保持当前版本，在 `dist/goetypunk/` 生成内容相同的 ZIP 与 MRPACK。两个文件的根目录均有 `modrinth.index.json` 和 `overrides/`。其中 `overrides/PCL/` 保存游戏实例设置。

每个版本都有独立文件名。同一版本重新打包且内容变化时，脚本先把旧 ZIP 和 MRPACK 成对备份到 `dist/goetypunk/历史版本/`，核对副本后再输出新包。

若修改了诡厄动力，先将新 JAR 放入 `goetypunk/src/overrides/mods`，再重建配套图纸与仪式。
