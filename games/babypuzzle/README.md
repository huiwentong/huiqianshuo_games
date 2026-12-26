# 宝宝拼图

用 Freeplane 打开 [宝宝拼图.mm](宝宝拼图.mm)，选中中心节点，按 Insert 添加玩法说明。当前仅有模板骨架，入口保持隐藏。

## 分支验证

在工作树根目录执行以下命令。临时脚本仅加载游戏库，主应用 APK 尚未包含此模块。

~~~powershell
./scripts/check-scope.ps1 -Id babypuzzle -Base main
. ./scripts/env.ps1
./gradlew.bat -I games/babypuzzle/preview.init.gradle :games:babypuzzle:testDebugUnitTest :games:babypuzzle:assembleDebug :app:assembleDebug --offline
~~~

## 主项目接入

请维护者复用此目录，在 settings.gradle.kts 注册 :games:babypuzzle，在 app/build.gradle.kts 添加对应依赖，在 GameRegistry.kt 添加 dev.local.games.gbabypuzzle.Entry。接入后移除 preview.init.gradle，使用 ./scripts/test-game.ps1 -Id babypuzzle -Offline 验证。