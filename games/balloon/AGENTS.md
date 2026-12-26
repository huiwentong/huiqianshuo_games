# 快乐戳气球

- 保留 BalloonGameEntry、balloon_ 资源前缀和原存档 audio / balloons.profile.v1。改动格式时兼容旧存档。
- Android 从关卡页或战绩页进入，Screen.LOBBY 表示返回宿主。桌面预览仍使用原有大厅。
- 规则测试在 src/test 下，使用仓库根目录的 .\scripts\test-game.ps1 -Id balloon 运行。修改 Canvas 交互时验证手机和平板布局。
