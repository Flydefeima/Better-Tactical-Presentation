# Better Tactical Presentation / 更好的战术据枪

<p align="center">
  <img src="src/main/resources/logo.png" alt="Better Tactical Presentation Logo" width="180">
</p>

<p align="center">
  <a href="https://www.minecraft.net/"><img src="https://img.shields.io/badge/Minecraft-1.21.1-62B47A.svg" alt="Minecraft"></a>
  <a href="https://neoforged.net/"><img src="https://img.shields.io/badge/NeoForge-21.1.x-orange.svg" alt="NeoForge"></a>
  <a href="https://github.com/Flydefeima/Better-Tactical-Presentation/blob/main/LICENSE"><img src="https://img.shields.io/badge/License-GPL--3.0-green.svg" alt="License"></a>
  <br>
  <a href="https://www.curseforge.com/minecraft/mc-mods/btpmod"><img src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/available/curseforge_vector.svg" alt="Curseforge"></a>
  <a href="https://modrinth.com/mod/btpmod"><img src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/available/modrinth_vector.svg" alt="Modrinth"></a>
</p>

---

## Overview / 概述

**Better Tactical Presentation** is an addon mod for [TaCZ](https://github.com/MCModderAnchor/TACZ) that refines the tactical tilting experience, making it more tailored to FPS players' preferences.

**Better Tactical Presentation** 是一款为 [TaCZ](https://github.com/MCModderAnchor/TACZ) 打造的附属模组，它优化了战术据枪体验，更贴合 FPS 玩家的习惯，并提供丰富的自定义选项。

---

## Features / 功能特点

- **Four Tilt Trigger Modes** (configurable): Default, Long Press, Zoom Stage, None.
  - **Default**: Press B (default) to toggle between "Aim Mode" and "Tilt Mode". Right-click to enter tilt, release to recover.
  - **Long Press**: B is disabled; short right-click toggles ADS, long right-click triggers tilt.
  - **Zoom Stage**: Treats "Tactical Tilt" as the final zoom stage; pick it with the zoom key, then right-click to enter tilt.
  - **None**: BTP does not take over any input.
- **Hold Tilt Key**: A separate hold-to-tilt trigger, independent of the selected mode. Can be toggled on/off in config.
- **Zoom Without Aiming**: Allows TaCZ scope zoom switching (V key) while not aiming, including gamepad support.
- **Zoom Level Display**: In Zoom Stage mode, pressing V shows the current zoom number; entering tilt shows "Tactical Tilt".
- **Magnification HUD**: Displays magnification changes with a background texture, slide-in and stacking animations; position, size, and opacity are configurable via `btp-hud.toml`.
- **Tilt Spread Modifier** – Adjustable bullet spread for tilt mode via config file.
- **Recoil Control While Tilting**: Reduces recoil while tilting, using the same mechanism as tilt spread reduction.
- **Disable Vanilla Crouch Tilt**: Option to disable TACZ's default "crouch to tilt" behavior.
- **Break Sprint**: Automatically disables sprinting while tilting.
- **Auto Exit on GUI Open**: Automatically exits tilt when any GUI (inventory, chat, etc.) is opened.

- **四种据枪触发模式**（可配置）：默认、长按、虚拟倍率档、禁用。
  - **默认**：按下 B 键（默认）在"瞄准模式"与"倾斜模式"间切换；右键按下进入据枪，松开恢复。
  - **长按**：B 键失效；右键短按切换开镜，长按进入据枪。
  - **虚拟倍率档**：将"战术据枪"作为最后一个倍率档位；缩放键选中，右键进入据枪。
  - **禁用**：BTP 不接管任何输入。
- **Hold Tilt 键**：独立于据枪模式的按住据枪触发键，可在配置中开关。
- **不开镜切换倍率**：允许在未开镜时按 V 键切换 TaCZ 瞄准镜倍率，含手柄支持。
- **倍率显示**：虚拟倍率档模式下，按 V 会显示当前倍率数字；进入据枪档显示"战术据枪"。
- **倍率提示 HUD**：带背景贴图、滑入与堆叠动画的倍率提示 HUD；可通过 `btp-hud.toml` 自定义位置、大小和透明度。
- **据枪散布倍率** – 通过配置文件调整据枪时的子弹散布倍率。
- **据枪后坐力控制**：据枪时降低后坐力，采用与据枪散布降低相同的机制。
- **禁用原版蹲下倾斜**：可关闭 TACZ 原版的"蹲下自动倾斜"功能。
- **打断疾跑**：据枪状态下自动禁用疾跑。
- **GUI 自动退出**：打开任何界面（背包、聊天等）时自动退出据枪。

> All keys and parameters are adjustable via the config file. Changes take effect immediately after saving.
>
> 所有按键和参数均可通过配置文件调整，保存后立即生效。

---

## Configuration / 配置说明

Config file: `.minecraft/config/btp-client.toml` / `.minecraft/config/btp-hud.toml`

配置文件位于 `.minecraft/config/btp-client.toml` / `.minecraft/config/btp-hud.toml`

### General / 通用
.minecraft/config/btp-client.toml

| Option | Type | Default | Description |
|--------|------|---------|-------------|
| `disableVanillaCrouchTilt` | boolean | `true` | Disable TACZ's default crouch-to-tilt behavior |
| `forceTiltOnAllGuns` | boolean | `true` | Ignore the gun's can_slide flag and always tilt when using BTP tilt |
| `breakSprint` | boolean | `true` | Force disable sprinting while tilting |
| `tiltSpreadMultiplier` | float | `0.3` | Spread multiplier while tilting (0.0\~2.0); synced to the server for hit detection |
| `resetToAimOnItemSwitch` | boolean | `true` | Reset to aim mode when switching items |
| `tacticalCrosshair` | string | `"DOT_1"` | Crosshair type while tilting (leave empty to disable override) |
| `enableZoomWithoutAim` | boolean | `true` | Allow TaCZ zoom switching (V key) while not aiming |
| `tiltRecoilMultiplier` | float | `0.5` | Recoil multiplier while tilting (0.0\~2.0) |

### Tilt Mode / 据枪模式
.minecraft/config/btp-client.toml

| Option | Type | Default | Description |
|--------|------|---------|-------------|
| `tiltTriggerMode` | enum | `DEFAULT` | Trigger mode: `DEFAULT`, `LONG_PRESS`, `ZOOM_STAGE`, `NONE` |
| `enableHoldTilt` | boolean | `true` | Hold HOLD_TILT_KEY to tilt; independent of tilt mode. Disable to turn off the key entirely |
| `interruptOnToggle` | boolean | `false` | (DEFAULT) Instantly interrupt current action when toggling modes |
| `showLongPressTiltMessages` | boolean | `true` | (LONG_PRESS) Show screen messages for right-click long press tilt |
| `longPressThreshold` | integer | `200` | (LONG_PRESS) Long press detection time (range 50\~2000 ms) |

### HUD / 界面提示
.minecraft/config/btp-hud.toml

| Option | Type | Default | Description |
|--------|------|---------|-------------|
| `enableZoomHintHud` | boolean | `true` | Enable the zoom hint HUD overlay |
| `xPosition` | float | `0.5` | Horizontal position ratio (0.0 = left, 1.0 = right) |
| `yPosition` | float | `0.2` | Vertical position ratio (0.0 = top, 1.0 = bottom) |
| `textScale` | float | `0.75` | Text scale ratio (1.0 = default Minecraft font size) |
| `backgroundScale` | float | `1.0` | Background texture scale ratio (1.0 = default size) |
| `backgroundAlpha` | float | `0.8` | Background opacity (0.0 = fully transparent, 1.0 = fully opaque) |
| `durationTicks` | integer | `40` | How long the hint stays on screen, in ticks (20 ticks = 1 second; range 10\~200) |

---

## Dependencies / 依赖要求

- **Minecraft**: 1.21.1
- **NeoForge**: 21.1.x (recommended 21.1.0 or higher)
- **[TaCZ](https://github.com/MCModderAnchor/TACZ)**: NeoForge 1.2.0 ~ 1.2.x (the 1.21.1 NeoForge build)

> This mod is primarily client-side. The server does not require it, but installing BTP on the server enables tilt spread sync for server-side hit detection.
>
> 本模组以客户端功能为主，服务端非必需；在服务端安装 BTP 可同步据枪散布，使服务端命中判定与客户端一致。

---

## License / 开源许可

GNU General Public License v3.0

---

## Credits / 致谢

- [TaCZ](https://github.com/MCModderAnchor/TACZ) Team for the excellent gun framework.
- [Sweda](https://github.com/Sweda666) for providing technical assistance.
- All testers and users who provided feedback.
- [TaCZ](https://github.com/MCModderAnchor/TACZ) 团队提供了优秀的枪械框架。
- [Sweda](https://github.com/Sweda666) 提供的技术支持。
- 所有测试人员与反馈用户。