# 宝宝拼图

用 Freeplane 打开 [宝宝拼图.mm](宝宝拼图.mm)，选中中心节点，按 Insert 添加玩法说明。当前仅有模板骨架，入口保持隐藏。

## 分支验证

已注册独立游戏库，主应用 APK 未包含此模块。可在主项目根目录验证骨架编译。

~~~powershell
. ./scripts/env.ps1
./gradlew.bat :games:babypuzzle:assembleDebug --offline
~~~

## 主项目接入

玩法完成后，在 app/build.gradle.kts 添加对应依赖，在 GameRegistry.kt 添加 dev.local.games.gbabypuzzle.Entry 并启用入口，使用 ./scripts/test-game.ps1 -Id babypuzzle -Offline 验证。
