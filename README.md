# Yangのtp

![Yangのtp 模组介绍](./Yangのtp-模组介绍.png)

一个面向 Minecraft Forge 服务器和单机世界的轻量传送模组。普通玩家无需 OP 权限，即可传送到其他在线玩家、保存 Home、通过 UI 快速回家，并使用 `/back` 返回上一个传送点或死亡点。

## 运行环境

- Minecraft：`1.20.1`
- Forge：`47.4.10`（官方 Recommended）
- Java：`17`
- Mod 版本：`1.0.1`
- Mod ID：`player_tp`

## 功能

- 普通玩家无需 OP 即可使用传送指令
- 传送到指定在线玩家，支持跨维度
- 每名玩家最多保存 10 个独立 Home
- Home 数据按玩家 UUID 隔离，不会互相覆盖
- `/homes` 提供原版箱子式传送 UI
- 左键 Home 图标直接传送
- 右键 Home 图标进入编辑界面
- 点击背包内物品可更换 Home 图标，不消耗物品
- `/back` 支持返回上一个 Mod 传送点或死亡点
- Home、图标和 Back 位置会随世界持久保存
- 单机、局域网和专用服务器均可使用
- 专用服务器可仅服务端安装，普通客户端无需安装本 Mod

## 指令

所有指令默认允许普通玩家使用，反馈只发送给执行者。

| 指令 | 说明 |
| --- | --- |
| `/htp <玩家名>` | 将自己传送到指定在线玩家的位置 |
| `/sethome` | 保存或覆盖默认 Home（名称为 `home`） |
| `/sethome <名称>` | 保存或覆盖一个命名 Home |
| `/home` | 返回默认 Home |
| `/home <名称>` | 返回指定 Home |
| `/homes` | 打开 Home 传送 UI |
| `/delhome` | 删除默认 Home |
| `/delhome <名称>` | 删除指定 Home，支持 Tab 补全 |
| `/back` | 返回上一个 Mod 传送点或最近死亡点 |
| `/yhelp` | 在游戏内查看全部指令帮助 |

## Homes UI

输入 `/homes` 后会打开三行箱子式界面：

1. 左键 Home 图标可立即传送。
2. 右键 Home 图标可打开编辑界面。
3. 在编辑界面点击玩家背包里的物品，即可将其设为该 Home 的图标。
4. 图标只记录物品类型，不会消耗、移动或复制玩家的物品。
5. 菜单中的展示图标不能被取走。

旧数据中没有自定义图标的 Home 会默认显示指南针。

## 安装

### 单机或局域网世界

1. 安装 Minecraft `1.20.1` 和 Forge `47.4.10`。
2. 将 `Yangのtp-1.0.1.jar` 放入游戏实例的 `mods` 文件夹。
3. 启动游戏并进入世界。

### 专用服务器

1. 确保服务端使用 Minecraft `1.20.1`、Forge `47.4.10` 和 Java 17。
2. 将 `Yangのtp-1.0.1.jar` 放入服务端的 `mods` 文件夹。
3. 重启服务器。

客户端通常不需要安装本 Mod。若某个 Home 使用其他 Mod 的物品作为图标，客户端也必须安装提供该物品的 Mod，否则该玩家本身就无法正常加入对应整合包服务器。

## 数据保存

Home 与 Back 数据保存在世界的 SavedData 中，并以玩家 UUID 分组。退出游戏、服务器重启或玩家死亡后数据仍会保留。

如果服务器在离线模式与正版验证模式之间切换，玩家 UUID 可能发生变化，旧数据可能无法自动关联到新的玩家身份。

## 从源码构建

构建前请安装 Java 17，并确认以下命令能够输出 Java 17：

```text
java -version
```

本项目已经包含 Gradle Wrapper，不需要单独安装 Gradle。

Windows PowerShell：

```powershell
.\gradlew.bat clean build
```

Linux 或 macOS：

```bash
chmod +x gradlew
./gradlew clean build
```

如果电脑安装了多个 Java 版本，请先将 `JAVA_HOME` 临时指向 Java 17 的安装目录，再执行构建命令。

构建成功后的 JAR 位于：

```text
build/libs/Yangのtp-1.0.1.jar
```

## 注意事项

- `/htp` 向所有普通玩家开放，服务器管理者应评估自由传送对生存、PVP 或领地玩法的影响。
- `/back` 记录本 Mod 的 `/htp`、`/home`、Homes UI 传送以及玩家死亡点，不保证捕获原版 `/tp` 或其他 Mod 发起的传送。
- Home 会保存精确坐标和朝向；如果目标位置后来变得危险，模组不会自动寻找替代安全位置。

## 许可证

All Rights Reserved（保留所有权利）。

### 中文说明

允许在免费的 Minecraft 整合包和服务器中使用本模组，并允许将未经修改的官方 JAR 作为免费整合包的一部分进行分发。禁止修改后重新发布、单独转载、出售本模组，或将本模组用于任何形式的付费下载。其他用途请事先取得作者的明确许可。

### English

This mod may be used in free Minecraft modpacks and on free Minecraft servers. The unmodified official JAR may be distributed only as part of a free modpack. You may not redistribute modified versions, re-upload this mod as a standalone download, sell it, or include it in any form of paid download. Explicit permission from the author is required for any other use.
