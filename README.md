# 欢乐游戏乐园

[多 Agent 与 Worktree 开发流程](docs/WORKTREE.md) · [协作规范](AGENTS.md) · [游戏模板](templates/game-template)

这是一个单 APK 的 Android 游戏大厅，目前仅收录《快乐戳气球》。在大厅点游戏卡片即可进入关卡页，点“我的成就与战绩”直接打开记录。音乐和音效开关在大厅和游戏之间同步。

## 项目结构

| 目录 | 职责 |
| --- | --- |
| [app](app/src/main/java/dev/local/balloons) | 唯一应用入口、Compose 大厅和游戏注册表 |
| [core/game-api](core/game-api/src/main/java/dev/local/gameapi) | GameEntry 接口、展示信息和共享音频设置 |
| [games/balloon](games/balloon) | 独立 Android Library，包含游戏 Activity、规则、绘制、资源及测试 |
| [scripts](scripts) | 环境、构建、模拟器、桌面预览及测试脚本 |

主应用通过 [GameRegistry](app/src/main/java/dev/local/balloons/registry/GameRegistry.kt) 读取游戏入口。子游戏不依赖主应用。Android 由子游戏的 finish() 返回宿主，旧版内置大厅只在独立桌面预览中显示。关卡存档沿用 audio 文件中的 balloons.profile.v1，应用 ID 保持不变。

## 构建

在项目根目录打开 PowerShell，执行以下命令。脚本会为当前会话加载本机已有的 JDK 和 Android SDK，Gradle 依赖缓存放在项目的 .cache 目录。

~~~powershell
.\scripts\check-env.ps1
.\scripts\build.ps1
~~~

构建脚本会生成并验证调试签名。输出文件为 [app-debug.apk](app/build/outputs/apk/debug/app-debug.apk)。首次成功构建后可用以下命令离线重建。

~~~powershell
.\scripts\build.ps1 -Offline
~~~

如需直接使用命令行工具，请先加载环境。更换电脑后可调整 [env.ps1](scripts/env.ps1) 中的两个本机路径。

~~~powershell
. .\scripts\env.ps1
.\gradlew.bat :app:assembleDebug
adb version
~~~

## 版本与范围

- JDK 17、Android SDK Platform 35、Build Tools 35.0.0、Platform Tools。
- Gradle 8.11.1、Android Gradle Plugin 8.9.2、Kotlin 与 Compose 编译器插件 2.1.20。
- 合集应用 dev.local.balloons，最低 Android 8.0（API 26），目标 API 35。
- 调试 APK 仅用于测试。未配置正式签名。

《快乐戳气球》的规则、存档和历史截图见[游戏说明](games/balloon/README.md)。


## 验证与试玩

- 运行 `.\scripts\test-game.ps1` 测试 Kotlin 规则和模拟对局。
- 本机可运行 `.\scripts\play-desktop.ps1` 使用已安装的 Android Studio Layoutlib 试玩。修改代码后先重新构建。桌面版使用鼠标和独立的 `.cache/desktop-profile.txt` 存档，不与 APK 同步。
