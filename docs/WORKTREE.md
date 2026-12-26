# 一个游戏一个 Worktree

## 1. 在主工作区建立骨架

以下用 demo 举例。命令均在项目根目录 PowerShell 中执行。首次构建需联网获取依赖，缓存齐备可加 `-Offline`。

~~~powershell
.\scripts\new-game.ps1 -Id demo -Name "示例游戏" -WhatIf
.\scripts\new-game.ps1 -Id demo -Name "示例游戏"
.\scripts\test-game.ps1 -Id demo
git diff
git add -- games/demo settings.gradle.kts app/build.gradle.kts app/src/main/java/dev/local/balloons/registry/GameRegistry.kt
git commit -m "注册示例游戏骨架"
~~~

ID 使用 2 至 30 位小写英文字母和数字，以字母开头。脚本从 templates/game-template 生成 Android Library，依次配置模块、应用依赖和注册表。保留三个 anchor 注释。脚本不提交 Git，也不会覆盖已有目录。多款游戏先逐个生成，再一起提交。

默认 enabled 为 false，仅隐藏大厅入口。模块及资源仍会打进 APK，发布前需审查包体和所有资源。

## 2. 分配独立开发目录

在 Codex 的新会话选择 Worktree，起点选择上述提交所在的 main，然后创建 game/demo 分支。也可在主目录用 Git 创建工作树，再在新目录打开会话。两种方法任选其一。

~~~powershell
git worktree add -b game/demo ../android_dev-demo main
git worktree list
~~~

开发任务示例

> 独立负责 games/demo/。读取根目录和模块的 AGENTS.md，在模块内完成玩法、UI、存档、音频、测试及文档。提交前执行范围检查和集成构建，列出未验证项目，不合并 main。

脚本通过 Git 公共目录复用主工作区的 Gradle 缓存。各目录的构建输出、模拟器配置和调试密钥分开。不同密钥签名的 APK 不能直接覆盖安装。升级验收请用主工作区构建，勿为覆盖安装清除存档。

## 3. 在游戏工作区开发与验收

将模块内 Entry.kt 的 enabled 改为 true 以显示卡片。用真实玩法、图标、简介和背景替换预览内容，资源以 demo_ 开头。入口使用显式 Intent，Activity 不对外导出。按需实现 recordsIntent。游戏不自行启动新的大厅。

~~~powershell
.\scripts\check-scope.ps1 -Id demo -Base main
.\scripts\test-game.ps1 -Id demo
.\scripts\build.ps1
~~~

范围检查比较分叉点以来的净改动，并检查暂存、未暂存和未跟踪文件。它不强制文件权限。模块测试执行 Gradle testDebugUnitTest 和完整应用构建。NO-SOURCE 表示尚无测试，不能算玩法通过。气球另有模拟对局，直接运行 test-game.ps1 可单跑这些用例。

在设备上验证大厅进入、暂停与继续、切后台、音频开关、退出返回、重进存档和其他游戏回归。提交游戏目录后再次运行范围检查。

## 4. 主工作区集成

审查 `git diff --stat main...game/demo` 和实际代码。通过后在 main 执行 `git merge --no-ff game/demo`。逐个合并，逐次运行目标游戏测试、气球回归和 build.ps1。验证签名、单一启动入口和设备交互后再归档工作树。APK 位于 app/build/outputs/apk/debug/app-debug.apk。
