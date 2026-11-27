# TaCZ 进服创造栏为空 —— 客户端修复补丁

## 是什么

给官方 `tacz-forge-1.20.1-1.2.0-hotfix.jar` 打一个字节码补丁：在 TaCZ 重建完自己的武器索引（`ClientIndexManager.reload()`）之后，顺手把原版创造栏的缓存（`CreativeModeTabs.tryRebuildTabContents`）也重建一次。

不改逻辑、不加依赖、不动服务端。

## 为什么有用

进服时服务端会把枪包数据推给客户端，TaCZ 收到后只重建**自己的**索引，而原版创造栏的物品列表是提前缓存好的。缓存里 TaCZ 那几个分类还是空的，于是 15 个分类开着就是空的 —— 直到 `/tacz reload`（它会触发一次整包资源重载）才恢复。

补丁就是在索引重建后补一次原版缓存重建，把这一步补上。

## 用法

需要 Java 17。

```bat
java -jar tacz-creativetabfix-1.0.0.jar "C:\...\mods\tacz-forge-1.20.1-1.2.0-hotfix.jar"
```

默认输出同目录的 `tacz-forge-1.20.1-1.2.0-hotfix-tabfix.jar`；也可以自己指定第二个参数作为输出路径。

然后把输出的 jar 改回原文件名、覆盖进 `mods\`，原来的 jar 建议先备份。

## 验证

进服后看 `logs/latest.log` 里有没有这样的行：

```
[TaCZ-CreativeTabFix/]: round 1: gun index size = 0
[TaCZ-CreativeTabFix/]: round 1: re-ran ClientIndexManager.reload(), size = 0
[TaCZ-CreativeTabFix/]: round 2: gun index size = 327
[TaCZ-CreativeTabFix/]: rebuild creative tabs ok: true
```

`gun index size` 从 0 变成非 0、然后出现 `rebuild creative tabs ok`，就是补丁起作用的完整路径。

## 注意

- 只对 TaCZ `1.2.0-hotfix`（`tacz-forge-1.20.1-1.2.0-hotfix.jar`）验证过。换版本后 `ClientIndexManager.reload()` 的名字或签名可能变化，补丁器会直接报 `reload()V not found` 而不是产出坏 jar。
- 这是**客户端**修复：每个玩家自己的 `mods` 里都得是这个补丁版，别人用原版 jar 进服依旧会看到空分类。不想让所有玩家都装，就在服务端保留“进服后执行 `/tacz reload`”的兜底方案。
- TaCZ 是 GPL-3.0。自己本地打补丁随便用；如果要**分发**改过的 jar，按 GPL 得提供对应源码（源码就在这个目录里：`CreativeTabRefresher.java` + `PatchTool.java`，依赖 ASM）。
- 补丁执行失败只会静默（写一条 debug 日志），不会让游戏崩。

## 文件

| 文件 | 说明 |
|---|---|
| `tacz-creativetabfix-1.0.0.jar` | 补丁器本体，ASM 已内嵌，`java -jar` 直接跑 |
| `src/PatchTool.java` | 补丁器源码（MIT） |
| `src/com/tacz/guns/client/resource/CreativeTabRefresher.java` | 注入进 TaCZ 的类（MIT） |
| `build.ps1` | 用 JDK 17 重新编译打包，只需一个 `asm-9.6.jar` |
| `BUILD.md` | 手工编译步骤与打包注意事项（匿名内部类必须一起打） |
| `LICENSE-NOTICE.md` | GPL-3.0 分发义务、MIT 声明、修改内容说明 |

重新构建：

```bat
powershell -ExecutionPolicy Bypass -File build.ps1 -Asm "C:\path\to\asm-9.6.jar"
```

## 分发前请读

`LICENSE-NOTICE.md` 里写了合规步骤。一句话版本：**分发改过的 TaCZ jar 时，同时给出这两个 java 文件 + 上游 tag `1.2.0-hotfix-forge-mc1.20.1` 的源码地址 + 修改说明**；或者干脆只发包里的补丁器，让别人自己去打。
