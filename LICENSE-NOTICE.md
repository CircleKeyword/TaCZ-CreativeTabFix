# 许可证与分发说明

## TaCZ 本体

TaCZ（Timeless & Classics Guns: Zero, `MCModderAnchor/TACZ`）以 **GPL-3.0** 发布。
本补丁器对 TaCZ 的字节码做修改，产物属于 GPL-3.0 所说的“基于该作品的修改版本”，
受 GPL-3.0 约束。

因此分发打过补丁的 TaCZ jar 时，需要同时提供**对应源码**。合规的最小做法：

1. 附上本目录的补丁源码（`src/PatchTool.java` + `src/com/tacz/guns/client/resource/CreativeTabRefresher.java`）
2. 明确写清对应的上游源码版本：
   `MCModderAnchor/TACZ`，tag `1.2.0-hotfix-forge-mc1.20.1`
   源码压缩包：`https://codeload.github.com/MCModderAnchor/TACZ/zip/refs/tags/1.2.0-hotfix-forge-mc1.20.1`
3. 说明“修改日期”与“修改内容”，即本文件下面第 3 节
4. 保留上游版权与许可声明，整体仍按 GPL-3.0 分发

更省事的做法：不直接分发改好的 jar，而是分发**本补丁器**，让使用者对自己下载的官方 jar
执行一次补丁。这样分发的只是补丁工具（MIT，见下），不涉及 TaCZ 的再分发。

## 本补丁器代码

`PatchTool.java` 与 `CreativeTabRefresher.java` 以 MIT 许可证释出：

```
Copyright (c) 2026 the patch authors

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

注意：一旦产物里含 TaCZ 的 class，分发那个产物就必须按 GPL-3.0 处理（上面第 1–4 条）。

## ASM

内嵌的 `org.objectweb.asm` 来自 ASM 9.6，以 BSD 3-Clause 发布，允许随二进制一起分发，
保留其版权头即可（ASM 的 `LICENSE.txt` 未修改地保留在
`https://gitlab.ow2.org/asm/asm/-/blob/master/LICENSE.txt`）。

## 上游联系方式

- TaCZ 仓库：https://github.com/MCModderAnchor/TACZ
- 上游 issue（本问题的现场记录，含日志与复现步骤）：
  `TaCZ 联机进服后创造栏 15 个分类为空`（提交前请先确认 1.2.0-hotfix 仍复现）

## 修改说明

修改日期：2026-11-27
修改内容：

1. 在 `com.tacz.guns.client.resource.ClientIndexManager.reload()` 的每个 `RETURN`
   之前插入一次 `invokestatic com.tacz.guns.client.resource.CreativeTabRefresher.schedule()V`
2. 新增类 `com.tacz.guns.client.resource.CreativeTabRefresher`（约 170 行，纯反射实现），
   在 TaCZ 重建武器索引后，调用原版
   `net.minecraft.world.item.CreativeModeTabs.m_269226_(FeatureFlagSet, boolean, HolderLookup$Provider)`
   重建创造栏内容缓存

未修改 TaCZ 的其他任何类。
