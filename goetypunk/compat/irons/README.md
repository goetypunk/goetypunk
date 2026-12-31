# Iron’s Lib 2.5.1 的 Forge 映射

这个小补丁只配合 [Iron’s Lib 2.5.1](https://modrinth.com/mod/irons-lib/version/7TGMTKoN) 的 Minecraft 1.20.1 Forge 发布文件使用。替换 Iron’s Lib 时，同时移除 `goetypunk_irons_mapping-1.0.0.jar`。如果上游包已自带映射，应优先测试上游文件。

2.5.1 的 Mixin 配置引用了缺失的 `irons_lib.refmap.json`。在整合包的第一次启动测试中，客户端无法找到 `GuiGraphics.renderItemDecorations`，主菜单尚未出现就退出了。另有三个阴影成员保留了开发环境的名字。

`targets.json` 记录了需要转换的成员。核对时参考了 2.5.0 中对应的目标，并逐项确认目标名称仍见于 2.5.1 的注解。构建脚本依照工作区的 Forge 官方名到 SRG 映射生成引用表。`ForgeNames.java` 仅处理 `Entity.remainingFireTicks`、`Entity.getSharedFlag` 和 `ServerGamePacketListenerImpl.player` 对应的精确类名、名称与类型组合。补丁不包含 Iron’s Lib 的类，也不修改其 JAR。

工作区已具备 JDK 17、Gradle 的 Mixin 0.8.5 和 ASM 9.7 缓存，以及 `.gpcheck/mappings.tsrg` 时，可从根目录运行以下命令，参数换成上游 JAR 的本地路径。

```powershell
python goetypunk/compat/irons/build.py "D:\Minecraft\mods\irons_lib-1.20.1-2.5.1.jar"
```

输出文件位于 `goetypunk/src/overrides/mods/`。映射针对原始上游文件，脚本会检查 SHA-512。游戏启动时还会检查 Iron’s Lib 版本。
