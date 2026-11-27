# 构建说明

补丁器本身只有一个 main 类 + 一个被注入的类，依赖 ASM 9.x（打包时内嵌）。

## 环境

- JDK 17（`javac` / `jar` 都在 PATH）
- `asm-9.6.jar`（Maven 坐标 `org.ow2.asm:asm:9.6`，或从任何 Forge 1.20.1 安装的
  `libraries/org/ow2/asm/asm/9.6/asm-9.6.jar` 取）

## 编译

```bat
set ASM=asm-9.6.jar
set OUT=build

javac -d %OUT%\classes -encoding UTF-8 --release 17 ^
      src\com\tacz\guns\client\resource\CreativeTabRefresher.java

javac -d %OUT%\tools -encoding UTF-8 --release 17 -cp %ASM% src\PatchTool.java
```

## 打包

`PatchTool` 里用 `getResourceAsStream("/com/tacz/guns/client/resource/CreativeTabRefresher.class")`
读取被注入的类，所以它必须原样放在 jar 的这个路径下；ASM 的 `org/objectweb/asm/**`
也要一起打进去，才能 `java -jar` 直接跑。

```bat
jar --create --file %OUT%\tacz-creativetabfix-1.0.0.jar ^
    --main-class PatchTool ^
    -C %OUT%\tools . ^
    -C %OUT%\classes com\tacz\guns\client\resource\CreativeTabRefresher.class ^
    -C asm-extract .
```

其中 `asm-extract` 是把 `asm-9.6.jar` 解开的目录（只要 `org/objectweb/asm/**`）。

> 注意：`PatchTool` 里有匿名内部类（`PatchTool$1.class`），必须一起打包，
> 只打 `PatchTool.class` 会在启动时报 `NoClassDefFoundError: PatchTool$1`。

## 验证

```bat
java -jar tacz-creativetabfix-1.0.0.jar tacz-forge-1.20.1-1.2.0-hotfix.jar test-out.jar
```

期望输出：

```
patched: tacz-forge-1.20.1-1.2.0-hotfix.jar
entries: 5932
sha256 : <hash>
```

再用 `javap -p -c -classpath test-out.jar com.tacz.guns.client.resource.ClientIndexManager`
确认 `reload()` 里有 `invokestatic .../CreativeTabRefresher.schedule:()V`。
