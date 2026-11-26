# AFK Pause

[English](#english) · [简体中文](#简体中文)

## English

Ever tried using your computer while AFK in Minecraft, only to find it sluggish? Want to switch seamlessly between playing Minecraft and using your computer for other tasks? Ever gone AFK on a server overnight, only to find yourself disconnected in the morning?

**AFK Pause** is built for these situations. It's lightweight and only needs to be installed on the client.

### Features

1. **AFK mode.** The pause menu gains an **Enter AFK** button. Click it to minimize Minecraft and suspend client-side work such as rendering and audio processing. This saves resources and significantly reduces the game's CPU and memory usage. Restore the window to exit AFK mode.

2. **AFK memory settings.** You can set a memory usage limit for the game process while AFK. The mod automatically optimizes memory usage to keep it below that limit.

   - `/afkpause heap` shows the current threshold.
   - `/afkpause heap 5120` sets the Java heap usage threshold to 5 GiB. The argument is in MiB.
   - `/afkpause heap 0` turns off AFK garbage collection tuning.

3. **Automatic reconnect.** If you lose your server connection while AFK, the mod automatically tries to reconnect. The first three attempts follow delays of 5, 15, and 30 seconds, respectively. If all three fail, the mod retries every 15 minutes. AFK mode continues after a successful reconnect.

4. **FTB Essentials integration.** With FTB Essentials installed, the mod automatically adds an `[AFK]` prefix to your nickname when you enter AFK mode and restores your original nickname when you leave.

### AI Use Disclosure

AI was used to write and test the mod and maintain the repository.

---

## 简体中文

想要在挂机时继续使用电脑却发现非常卡顿？想要在玩 MC 和使用电脑做其他事情之间快速无缝切换？想要在服务器整夜挂机，早上却发现掉线？

**AFK Pause** 正是为解决这些问题而生。它非常轻量，只需在客户端安装。

### 功能

1. **挂机模式。** 你的暂停界面会新增一个挂机按钮，点击挂机按钮，你的 MC 窗口将被最小化，同时客户端的渲染、声音等无用计算将被消除，从而节省大量资源。游戏进程的 CPU 和内存占用将会显著下降。还原窗口即可退出挂机。

2. **挂机内存设置。** 你还可以配置挂机状态下你所希望的游戏进程内存占用最大值，模组将自动优化至该值以下。

   - `/afkpause heap` 查看当前阈值。
   - `/afkpause heap 5120` 将 Java 堆用量阈值设为 5 GiB，参数单位为 MiB。
   - `/afkpause heap 0` 关闭挂机 GC 加速。

3. **自动重连。** 如果在挂机状态下与服务器断开连接，模组将自动尝试重连。首轮尝试三次，依次等待 5、15、30 秒。之后每 15 分钟尝试一次。重连成功后继续挂机。

4. **FTB Essentials 联动。** 如果安装了 FTB Essentials，挂机时还会自动给昵称加上 `[AFK]` 前缀，退出挂机时会还原原昵称。

### AI 使用声明

在模组代码编写、模组测试和仓库维护中使用了 AI。
