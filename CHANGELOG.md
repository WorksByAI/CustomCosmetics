# Changelog

## 3.6.1

**新增功能**

- 在「连接 → 头像」中，可将所有玩家的头像显示在头顶、名牌左侧或右侧。该设置同样适用于位置共享和队友共享，只影响自己的画面。
- Module List HUD 默认关闭，已保存的开关状态保持不变。
- Performance HUD 新增 CPS 显示，分别统计最近一秒的鼠标左键和右键点击次数。
- Performance HUD 新增按键显示，实时高亮移动键、跳跃键和鼠标按键，可在 HUD 管理器中单独移动和缩放。
- FPS、TPS、延迟、CPS 和按键显示可分别开启边框，调整颜色和粗细（1–3 像素）。
- FPS、TPS 和延迟可分别设置刷新间隔，范围为 50–5000 毫秒，默认均为 250 毫秒。
- 同一缩放下，FPS、TPS、延迟和 CPS 统一使用 70 × 17 像素的居中显示框，仍可单独移动和缩放。
- 性能 HUD 的每种颜色均可单独开启动态彩虹色，包括边框和按键按下时的颜色。关闭后恢复原色。
- 收益追踪新增玩法多选，可按钓鱼、挖矿等玩法筛选物品。开启「仅专属掉落」可排除已知的共享掉落。筛选时不计钱包变化。
- 性能 HUD 设置页按组件分栏，切换后可直接预览效果，按需展开内容和外观设置。
- 在 HUD 管理器里右键点击预览或列表中的名称，即可打开对应设置。
- Cheating 版将 Module List Style 放在「选择 HUD」旁，常规和模块两页都能直接打开。
- Module List 默认不显示背景，保留已保存的背景开关、颜色和透明度。
- Cheating 版的 Auto Clicker 现可在单人世界和所有多人服务器中使用。
- Auto Clicker 的左右键上限分别提高到 25 CPS，容器内连点同样生效。
- 移除 Action Rings 及其编辑器，保留独立计时命令 `/csbdungeon timer`。

**问题修复**

- CPS 和按键显示在相同缩放下默认等宽。开启吸附后，将两者上下拖近即可沿中线对齐。
- 修复 Cheating 版中 CPS 和按键显示漏记 Auto Clicker 在游戏内触发的左右键点击的问题。
- 延迟 HUD 改用 F3+3 网络图表的最新往返时间，修复玩家列表延迟固定时一直显示 1 ms 的问题。关闭图表后仍会按设置测量。
- 修复 HUD 管理器在预览重叠时隐藏延迟等小组件的问题。从性能 HUD 设置进入位置编辑时会选中当前组件。
- 统一聊天与背包中的宠物掉落标识，避免同一只宠物重复计入收益或查不到拍卖行价格。

<details>
<summary>English</summary>

- new feat: Show avatars above, to the left or to the right of nametags and sharing labels on your screen.
- new feat: Turn off the Module List HUD by default and keep existing preferences.
- new feat: Show separate left and right clicks per second in the Performance HUD.
- new feat: Highlight movement, jump and mouse inputs in Keystrokes and adjust its position and scale in HUD Manager.
- new feat: Customize border color and thickness (1-3 px) separately for FPS, TPS, Ping, CPS and Keystrokes.
- new feat: Set separate refresh intervals for FPS, TPS and Ping from 50 to 5000 ms. Each defaults to 250 ms.
- new feat: Center FPS, TPS, Ping and CPS in matching 70 x 17 px boxes with independent positioning and scaling.
- new feat: Toggle Chroma for each Performance HUD color, including borders and pressed keys. Turning it off restores the saved color.
- new feat: Filter Profit Tracker by one or more activities such as fishing and mining. Exclusive Drops Only excludes known shared drops. Filtered totals exclude purse changes.
- new feat: Preview each Performance HUD widget in its own tab and expand its content and appearance controls as needed.
- new feat: Right-click a HUD preview or its name in the picker to open its settings.
- new feat: Open Module List Style beside Select HUD on both the General and Modules tabs in the Cheating edition.
- new feat: Hide the Module List background by default and keep saved background preferences.
- new feat: Use Auto Clicker in singleplayer and on all multiplayer servers in the Cheating edition.
- new feat: Set Auto Clicker up to 25 CPS per mouse button, including in containers.
- new feat: Remove Action Rings and its editor while keeping the standalone `/csbdungeon timer` command.
- bug fix: Match the default CPS and Keystrokes widths at the same scale and snap their centers together when stacked.
- bug fix: Count in-game Auto Clicker inputs in CPS and Keystrokes in the Cheating edition.
- bug fix: Use the latest F3+3 round-trip sample for Ping so a fixed player-list value cannot leave it stuck at 1 ms. Keep sampling at the selected interval with the chart closed.
- bug fix: Keep small previews such as Ping visible when HUDs overlap. Opening the layout editor from Performance HUD selects the current widget.
- bug fix: Match pet drops across chat and inventory to prevent double counting and missing auction prices.

</details>

## 3.6.0

**新增功能**

- 可在「连接」中裁剪照片并提交审核。审核通过后，头像会显示在玩家名牌、位置共享标记和队友共享标记上方。
- 可统一调整所有玩家的头像大小，仅在自己的屏幕上生效。
- 「像素风」饰品新增经典末影龙翼、鞘翅、红蘑菇帽、史莱姆和末地水晶。
- 饰品会随玩家的动作自然摆动。
- 迷你分身（Mini-Me）改用更紧凑的坐姿，肩上的托盘也可自定义。
- HUD 管理器新增元素选择器，可直接在当前界面调整所选元素的设置。
- 自定义头衔支持用 `&z` 显示流动的彩虹色文字。
- 将头衔前缀留空即可隐藏头衔。只填颜色代码时，颜色会应用到玩家名上。

**问题修复**

- 头衔只有颜色代码时，优先保留玩家自定义的名字颜色。
- 隐藏头衔后，玩家名前不再多出一个空格。
- 调整饰品位置时，可旋转、缩放和重置预览。
- 修复了在 Minecraft 26.3 及更高版本中裁剪头像或披风时无法用鼠标左键拖动的问题。
- 饰品和衣橱预览现在能适配缩放后的体型、细手臂模型和穿戴的盔甲。
- 修复了 Sodium 优化实体渲染时饰品变形的问题。
- 减少了绘制共享标记和披风设置界面时每帧分配的内存。
- Dojo 的粒子处理逻辑现已兼容 Minecraft 26.2 至 26.4.1。
- 在 Minecraft 26.4 和 26.4.1 中，「受击颜色」不再向已关闭的纹理写入数据。
- 修复了 Minecraft 26.4 和 26.4.1 中动态模糊着色器失效的问题。
- 修复了 Minecraft 26.4 和 26.4.1 中天空渲染异常的问题。
- 在 Minecraft 26.4 和 26.4.1 中，世界内的文字能正确应用自定义字体的平滑设置。
- 及时释放不再使用的动态模糊缓冲区和自定义纹理。
- 退出 Minecraft 26.3 时，会清理 SkyHanni 9.9.0 和 Devonian 1.39.9 遗留的 Chroma 缓冲区。

<details>
<summary>English</summary>

- new feat: Crop and submit a profile photo for review in Connections and show approved avatars above nametags, Location Sharing and Party Sharing markers.
- new feat: Adjust the size of all players' avatars on your screen.
- new feat: Add Classic Dragon Wings, Elytra, Mushroom Cap, Slime and End Crystal to Pixel equipment.
- new feat: Animate equipment with player movement.
- new feat: Give Mini-Me a compact seated pose and a customizable shoulder tray.
- new feat: Simplify HUD Manager with an element picker and inline controls.
- new feat: Use `&z` for animated rainbow text in custom ranks.
- new feat: Hide a rank with an empty prefix or use a color code alone to tint the player name.
- bug fix: Preserve custom name colors when a rank contains only a color code.
- bug fix: Remove the extra space before names with hidden ranks.
- bug fix: Let players rotate, zoom and reset the preview while adjusting equipment positions.
- bug fix: Restore left-button dragging in avatar and cape crops on Minecraft 26.3 and later.
- bug fix: Fit equipment and wardrobe previews to scaled players, slim arms and armor.
- bug fix: Preserve equipment shapes when Sodium optimizes entity rendering.
- bug fix: Reduce per-frame allocations for sharing markers and cape settings.
- bug fix: Keep the Dojo particle handler compatible with Minecraft 26.2 through 26.4.1.
- bug fix: Prevent Hit Color from writing to a closed texture on Minecraft 26.4 and 26.4.1.
- bug fix: Restore motion blur shaders on Minecraft 26.4 and 26.4.1.
- bug fix: Restore sky rendering on Minecraft 26.4 and 26.4.1.
- bug fix: Respect custom font smoothing in world text on Minecraft 26.4 and 26.4.1.
- bug fix: Release motion blur buffers and custom textures when they are no longer in use.
- bug fix: Close leftover Chroma buffers from SkyHanni 9.9.0 and Devonian 1.39.9 on Minecraft 26.3 shutdown.

</details>

## 3.5.6

**新增功能**

- Legit 和 Cheating 各用一个 JAR 即可兼容 Minecraft 26.2 至 26.4.1。**本次发布时，Minecraft 26.4 和 26.4.1 尚未经过测试。**
- 新增 Action Rings，可在游戏内编辑触发区域，设置到达指定位置时执行的动作。
- Auto Leap 新增两个触发时机，可在 Maxor 死亡或 M7 的 Necron 死亡时自动传送。
- Chronomatron 会高亮当前和下一个方块，其余方块显示为灰色。

<details>
<summary>English</summary>

- new feat: Support Minecraft 26.2 through 26.4.1 in one JAR per edition. Minecraft 26.4 and 26.4.1 are marked untested for this release.
- new feat: Add Action Rings and an in-game editor for location-based actions.
- new feat: Add Auto Leap triggers for Maxor and M7 Necron deaths.
- new feat: Highlight the current and next Chronomatron tiles and gray out the others.

</details>

## 3.5.5

**问题修复**

- 开启或关闭模块时，模块列表（Module List）不再偏离设定位置。
- 首次打开 HUD 管理器时即可拖动模块列表。
- 移除了重复的物品外观共享提示。
- 在 Minecraft 26.3 中，SkyHanni Chroma 渲染游戏世界中的灰度文字时不再导致崩溃。
- 使用自定义字体绘制透墙可见的文字时，会正确绑定 SkyHanni Chroma 的着色器参数。
- 关闭 SkyHanni 9.9.0 的 Chroma 后，字符不再残留之前的颜色。

<details>
<summary>English</summary>

- bug fix: Keep the Module List anchored when toggling modules.
- bug fix: Allow dragging the Module List the first time HUD Manager opens.
- bug fix: Remove the redundant item appearance sharing tooltip.
- bug fix: Prevent SkyHanni Chroma crashes when rendering grayscale world text on Minecraft 26.3.
- bug fix: Bind SkyHanni Chroma uniforms when drawing see-through text with custom fonts.
- bug fix: Clear stale glyph coloring after disabling SkyHanni 9.9.0 Chroma.

</details>

## 3.5.4

**新增功能**

- 「便捷功能」和 HUD 管理器新增参考 Baity 设计的「纸娃娃」，可在屏幕上显示玩家模型。
- HUD 元素可向屏幕任意一侧拖动，最多能将元素的一半移出屏幕。
- 「便捷功能」和 HUD 管理器新增 FPS、TPS 和延迟（Ping）显示，可分别设置样式。
- 各个 HUD 元素可单独设置字体，背景默认透明。TPS 显示可调整小数位数。

**问题修复**

- 计算 TPS 时优先使用最近的采样数据，收不到更新时不再推算 TPS。
- 移除了 TPS 数值前的约等号。
- 在 Vulkan 下启用内置字体平滑时，会清空字形图集中的留白区域。

<details>
<summary>English</summary>

- new feat: Add a Baity-inspired Paper Doll to QOL and the HUD Manager.
- new feat: Let HUDs move halfway past any screen edge.
- new feat: Add individually styled FPS, TPS, and Ping overlays to QOL and the HUD Manager.
- new feat: Add independent HUD fonts and configurable TPS precision, with transparent background defaults.
- bug fix: Prefer recent TPS samples without inventing a rate when updates stop.
- bug fix: Show TPS without an approximation prefix.
- bug fix: Clear glyph atlas padding for smooth built-in fonts on Vulkan.

</details>

## 3.5.3

**新增功能**

- Cheating 版新增渲染选项 No Gemstone Desync，修复挖掘宝石后相邻方块未及时更新的问题。

**问题修复**

- 取消物品共享后立即生效，对应的共享槽位会在下次同步成功时刷新。
- 收益追踪从空闲状态恢复时，只补计尚未统计的储物袋活动时间。
- 减少了队伍聊天和伤害数字显示时的内存分配，避免重复测量模块名称的宽度。
- 减少了不必要的实时消息打包和披风目录扫描。
- 开启 Use ClickGUI Font 后，模块列表会使用「模组设置字体」。
- 重新打开 ClickGUI 时，会保留上次选中的字体配置。

<details>
<summary>English</summary>

- new feat: Add the No Gemstone Desync rendering option to the Cheating edition.
- bug fix: Stop sharing an item immediately and refresh its shared slot on the next successful sync.
- bug fix: Count only previously uncounted Sacks time when Profit Tracker resumes after idle.
- bug fix: Reduce allocations in party chat and damage labels and avoid repeated module label measurements.
- bug fix: Avoid redundant realtime envelopes and cape catalog scans.
- bug fix: Use the Mod Settings Font for the Module List HUD when Use ClickGUI Font is enabled.
- bug fix: Remember the selected font profile when reopening ClickGUI.

</details>

## 3.5.2

**新增功能**

- 开关 Cheating 模块时，可选择显示带有快速过渡动画的半透明通知。
- 队友共享和位置共享可分别设置名牌背景不透明度和文字阴影。
- Auto Clicker 可选择在容器界面内连点。
- 「原版修复」可隐藏资源重载时的全屏界面，并可选择显示进度条。

**问题修复**

- Auto Clicker 在容器中连点时，按住 Shift 仍可快速移动物品。
- 玩家潜行时，共享名牌会保持在站立时的高度。

<details>
<summary>English</summary>

- new feat: Add optional, translucent Cheating toggle notifications with quick animations.
- new feat: Add separate nametag background opacity and text shadow settings for Party and Location Sharing.
- new feat: Add optional container clicking to Auto Clicker.
- new feat: Hide the resource reload overlay and optionally show a progress bar in Vanilla Fixes.
- bug fix: Preserve Shift quick-move actions when Auto Clicker repeats container clicks.
- bug fix: Keep shared nametags at standing height when a player crouches.

</details>

## 3.5.1

**新增功能**

- 昵称新增动态「闪光」（Sparkle）渐变效果，并支持与其他玩家同步昵称前缀。
- 可在「原版修复」中检查按键冲突，并重新绑定键盘和鼠标按键。
- 可自定义并同步昵称后缀，也可分别设置和同步前缀与后缀的颜色。
- 可单独调整 SkyBlock 等级颜色，原本显示的等级数值保持不变。
- 昵称中的表情符号按需下载，已缓存的图片可直接复用。
- 自动下载并缓存默认字体 Work Sans ShuSong。
- 可在主设置窗口中浏览 Cheating 的分类和模块。

**问题修复**

- 修复了使用 SDL 时无法打开键盘总览的问题。总览中会区分调试快捷键和按键冲突。
- 加宽了键盘总览中的操作下拉菜单，可同时看到更多选项。
- 昵称前后缀能正确显示彩色表情符号和由多个字符组成的旗帜表情。
- 已保存的昵称颜色预设会正确显示「闪光」标签。
- 所有模块统一使用同一个 HUD 管理器。
- 修复了 Cheating 版首次启动时未加载 Cheating 模块的问题。
- HUD 管理器的工具栏不再遮挡 Boss 血条，也可拖动到其他位置。
- 默认仅在模组设置界面使用内置字体。

<details>
<summary>English</summary>

- new feat: Add an animated Sparkle nickname gradient and a shared nickname prefix.
- new feat: Inspect binding conflicts and reassign keyboard and mouse controls in Vanilla Fixes.
- new feat: Customize and sync nickname suffixes and independent prefix and suffix colors.
- new feat: Customize SkyBlock level colors while preserving the displayed level.
- new feat: Download nickname emoji on demand and reuse cached images.
- new feat: Download and cache the default Work Sans ShuSong font.
- new feat: Browse Cheating categories and modules inside the main settings window.
- bug fix: Open the keyboard overview on SDL and distinguish debug shortcuts from key conflicts.
- bug fix: Show a wider action dropdown with more visible choices in the keyboard overview.
- bug fix: Render color emoji and joined flags in nickname prefixes and suffixes.
- bug fix: Show the Sparkle label for saved nickname color presets.
- bug fix: Use one HUD Manager for all modules.
- bug fix: Load Cheating on the first launch with the Cheating edition.
- bug fix: Move the HUD Manager toolbar away from the boss bar and make it draggable.
- bug fix: Use the built-in font by default only in mod settings.

</details>

## 3.5.0

**新增功能**

- 收益追踪可选择按集市（Bazaar）的即时卖出价或即时买入价计价。
- 可在背包界面暂停或继续收益追踪计时。
- Auto Croesus 新增两种交互模式。Aura 可与附近的 Croesus 交互，Triggerbot 则在准星对准 Croesus 时交互。
- ClickGUI 改用三栏布局，分类栏带有过渡动画，首页内容分两列显示。
- ClickGUI 的控件会根据可用宽度自动分行对齐，各分区通过不同的文字样式区分。
- 重新设计了 Cheating 菜单，采用圆角模块卡片和统一的玻璃风格布局。
- 默认使用随模组提供的 Work Sans ShuSong 字体，支持中文显示。
- 字体样式更改后自动生效，移除了多余的样式按钮。
- 「Hypixel 头衔」改用下拉菜单，并提供更紧凑的预览。
- 皮肤模型改用下拉菜单选择，皮肤文件操作也更简便。
- CustomSkyBlock 的按键绑定改为保存在模组配置中，已有绑定会自动迁移。
- 重新整理了 SkyBlock 设置，按功能分组排列控件，并缩小了预览区域。

**问题修复**

- 将 HUD 管理器的工具集中到更大的弹出菜单，腾出屏幕四角。
- Cheating 菜单的展开和收起图标会跟随主题配色，鼠标悬停时显示圆角边框。
- 「原版修复」改用文字链接导航。
- 队友共享和位置共享的控件按类型分组显示。
- 收益追踪首次收到储物袋收益提示时，使用提示中的完整时长计算累计时间和每小时收益。
- 更多客户端回调在遇到可恢复的错误时会单独处理，并在聊天栏中提示。
- 收益追踪从空闲状态恢复时，会补计储物袋的活动时间，最多补计一个空闲超时周期。
- 收益追踪会复用背包数据缓冲区，并减少 HUD 文字的重复排版。
- 更新了地牢问答的答案，现在还能识别三种新的 Ice Fill 冰面谜题房间布局。
- 「字体」设置中的「使用粗体」与「文字阴影偏移」并排对齐。
- 面板越透明，玻璃反光也会越淡。
- 「字体」设置中的「字符范围」移到了「字体配置」旁。
- 恢复了 ClickGUI 分区标题旁的主题色装饰。
- 对齐了「动画」设置中的剑格挡按钮和共享控件。
- 修复了 ClickGUI 切换分栏时模块行颜色不一致的问题。
- 移除了 ClickGUI 的分隔线和「设置」中重复的版本号。
- 从 Cheating 中移除了 Custom Triggers 模块。
- 移除了 Minecraft 26.1.2 的兼容代码。

<details>
<summary>English</summary>

- new feat: Choose Bazaar instant sell or instant buy prices in Profit Tracker.
- new feat: Pause and resume the Profit Tracker timer from its inventory controls.
- new feat: Add Aura and Triggerbot interaction modes to Auto Croesus.
- new feat: Add a three-column ClickGUI layout with an animated category column and a two-column Home.
- new feat: Align ClickGUI controls in responsive rows and distinguish sections with typography.
- new feat: Redesign the Cheating menu with rounded module cards and a shared glass layout.
- new feat: Use the bundled Work Sans ShuSong font by default, with Chinese glyphs.
- new feat: Apply font style changes automatically and remove redundant font style buttons.
- new feat: Use dropdowns and a compact preview for Hypixel Rank.
- new feat: Use a skin model dropdown and simplify skin file actions.
- new feat: Save CustomSkyBlock keybinds in the mod configuration and migrate existing bindings.
- new feat: Reorganize SkyBlock settings with grouped controls and compact previews.
- bug fix: Keep HUD Manager corners clear by collecting tools in a larger popup menu.
- bug fix: Use theme-aware disclosure icons and rounded hover outlines in Cheating.
- bug fix: Use text links for Vanilla Fixes navigation.
- bug fix: Group Party Sharing and Location Sharing controls by type.
- bug fix: Seed Profit Tracker uptime and hourly profit from the first Sack gain's full reported duration.
- bug fix: Isolate recoverable errors in additional client callbacks and report them in chat.
- bug fix: Credit Sack activity when Profit Tracker resumes from idle, capped at the idle timeout.
- bug fix: Reduce repeated inventory allocations and HUD text layout work in Profit Tracker.
- bug fix: Update dungeon quiz answers and recognize three more Ice Fill room variants.
- bug fix: Align Bold Font next to Text Shadow Offset in the Fonts settings.
- bug fix: Fade the glass reflection with the panel opacity.
- bug fix: Place Character Scope beside Font Profile in Fonts.
- bug fix: Restore theme-colored accents beside ClickGUI section headings.
- bug fix: Align sword blocking buttons and sharing controls in Animations.
- bug fix: Keep module row colors consistent during ClickGUI column transitions.
- bug fix: Remove ClickGUI divider lines and the duplicate version label in Settings.
- bug fix: Remove Custom Triggers from Cheating.
- bug fix: Remove Minecraft 26.1.2 compatibility code.

</details>

## 3.4.4

- new feat: Add the Experimental Features addon and show the Addons tab when installed.
- new feat: Stop addon mining after a server-forced camera turn greater than 45 degrees.
- new feat: Show mining target outlines with configurable color and thickness in Experimental Features.
- new feat: Choose full-block or collision shapes for mining aim and outlines.
- new feat: Configure separate Chinese and English fonts and text styles.
- new feat: Choose a separate font and text style for mod settings.
- new feat: Add distance scaling, close-range hiding and tracers to Player Nametag.
- new feat: Add independent Nuker toggles to the Block, Mithril, Gemstone, Ore and Metal miners.
- new feat: Limit automatic mining camera turns with a configurable maximum angle.
- new feat: Add a collapsible outline color palette and a responsive two-column addon settings layout.
- new feat: Configure optional addons in the native Cheating UI and save their settings in addon.json.
- new feat: Add powder mining, Crystal Hollows navigation, fishing, Xray, HUDs and other gameplay tools to the optional addon.
- new feat: Track natural drops and crafted, smelted or forged items separately in Profit Tracker.
- new feat: Add a configurable 50-1500 ms turn-duration range for mining, Auto Walk and nearby defense.
- new feat: Configure camera rotation and obstructed targeting independently for each mining module.
- new feat: Move Player Nametag into Cheating Render with vanilla styling and adjustable background and shadow.
- new feat: Show addon HUDs in the main HUD Editor and addon modules in the Cheating Module List.
- new feat: Add background opacity controls for the addon HUDs.
- new feat: Add optional automatic fishing casts with a configurable random delay range.
- new feat: Add decimal mining reach controls up to 6 blocks.
- new feat: Add camera rotation controls and optional obstructed mining in singleplayer.
- new feat: Add numeric input fields to settings sliders.
- new feat: Replace head textures for all copies of a SkyBlock item by item ID.
- bug fix: Keep addon HUDs visible in chat, inventory and mod settings.
- bug fix: Use the HUD Editor for Player Radar positioning and default its scale to 100%.
- bug fix: Style the Player Radar settings hint with the active theme.
- bug fix: Move addon keybinds into their module settings and remove the HUD layout shortcut.
- bug fix: Simplify Powder Nuker settings and group chest controls at the bottom.
- bug fix: Apply the optional obstructed-target setting on multiplayer servers.
- bug fix: Simplify mining settings and remove the wrong-item chat notice.
- bug fix: Simplify experimental mining settings and remove fishing tooltips.
- bug fix: Render the reset icon next to settings sliders without clipping it.
- bug fix: Keep Cheating modules and Experimental Features in English.
- bug fix: Make mining camera turns move quickly at first and settle smoothly.
- bug fix: Load OpenType CFF fonts and use softer custom-font shadow and sampling defaults.
- bug fix: Smooth custom fonts on world nametags and remove dark edges from grayscale glyphs.
- bug fix: Restore transparency to occluded custom-font nametags on Minecraft 26.3.
- bug fix: Rename the addon modules to Block Miner and Gemstone Powder Macro.
- bug fix: Remove Player Nametag health and default to 15% background opacity and 256 blocks of range.
- bug fix: Rename Player Nametag to Nametag and raise labels above the player's head.
- bug fix: Composite custom-font Nametag shadows in screen space to keep them stable while turning.
- bug fix: Preserve vanilla see-through nametag rendering when using custom fonts, including nearby players and NPCs.
- bug fix: Preserve glyph transparency on chroma tooltips with custom fonts on Minecraft 26.3.
- bug fix: Prevent a world nametag crash when gradient glyphs follow Chroma glyphs.
- bug fix: Apply the new Experimental Features mining defaults on first use and reset.
- bug fix: Cancel active addon mining when its toggle hotkey switches it off.
- bug fix: Enable camera aiming by default in Block Miner and remove its same-block cooldown.
- bug fix: Activate Open Chests only while Gemstone Powder Macro is enabled.
- bug fix: Pause Gemstone Powder Macro mining while a screen is open.
- bug fix: Show a single mining target outline and hide edges behind its front faces.
- bug fix: Label addon mining distance controls Range and default them to 5.5 blocks.
- bug fix: Use consistent Miner names in the addon settings, keybinds and module list.
- bug fix: Soften jagged edges on mining target outlines.
- bug fix: Group shared outline and rotation options under Mining Settings.
- bug fix: Restore left-button rotation in the Equipment preview on Minecraft 26.3.
- bug fix: Require the mining crosshair to hit the selected block before digging.
- bug fix: Remove the mining statistics HUD, its tool warning overlay, and the Region HUD settings.
- bug fix: Remove Nearby Mining and the unused latency setting.
- bug fix: Remove the retired addon categories, corpse overlay and structure radar.
- bug fix: Consolidate addon mining settings and follow the configured GUI translucency.
- bug fix: Restore addon HUD dragging on 26.3.
- bug fix: Let the server preserve partial mining progress and wait for delayed block confirmations before retrying.
- bug fix: Exclude items restored after rejected drops from Profit Tracker.
- bug fix: Automatically save integrated Motion Blur settings.

## 3.4.3

- new feat: Announce Glacite Mineshaft IDs and corpse counts in party chat.
- new feat: Report Profit Tracker price download failures in chat once per source until recovery.
- new feat: Refresh Profit Tracker item metadata and Sack categories in the background and cache them for offline use.
- bug fix: Refresh open Profit Tracker lists when market prices change and retry stalled price downloads.
- bug fix: Update the bundled Profit Tracker item catalog for the current SkyBlock items.
- bug fix: Show Golemforge in island lists while preserving its existing waypoint scope.

## 3.4.2

- new feat: Track drops from all sacks and market-priced inventory pickups using Bazaar and Auction House prices in both editions.
- new feat: Filter profit by item or category and bind a key to toggle the HUD.
- new feat: Set the idle timeout for coins per hour from 15 to 120 seconds.
- new feat: Drag the scrollbar to browse the Profit Tracker item list.
- new feat: Hide or remove individual Profit Tracker entries from the inventory HUD.
- new feat: Configure gemstone pricing tiers and idle behavior in Profit Tracker settings.
- new feat: Scroll and search session drops directly in the inventory Profit Tracker HUD.
- new feat: Clear the profit HUD search and reset session totals from the HUD or with /csbresetprofittracker.
- new feat: Manage mining, vanilla and edition-specific HUDs from one editor.
- new feat: Add a compact mining profit HUD with inventory hover controls for prices, gem tiers, idle behavior, sorting and formatting.
- new feat: Add mining HUD background, opacity and text shadow settings.
- new feat: Show total active time and the idle pause state in Profit Tracker.
- new feat: Configure abbreviations separately for item quantities, item values, and session and hourly profit.
- new feat: Track net purse changes while excluding bank and market transactions.
- new feat: Track announced rare drops and Hunting Box shards without duplicating Sack or inventory loot.
- new feat: Highlight the quantity and value of new Profit Tracker drops in green for ten seconds.
- new feat: Color Profit Tracker item names by rarity and use unit-specific lowercase abbreviations for coin values.
- new feat: Hide or clear the Purse Change row with the same controls as item rows.
- new feat: Drag the scrollbar to browse the Profit Tracker HUD in inventory screens.
- bug fix: Keep HUDs visible behind the settings panels.
- bug fix: Reconcile compaction using whole delivered items and keep remaining raw loot in its original form.
- bug fix: Apply Double or Nothing outcomes only to matching rare-drop chat announcements.
- bug fix: Keep editor controls clear of the top-left HUDs and allow dragging through overlapping controls.
- bug fix: Include Profit Tracker in Module HUDs and hide the in-game HUD when there are no tracked drops.
- bug fix: Reconcile quick crafting and transfers to avoid counting the same loot twice.
- bug fix: Keep HUD Manager drag targets aligned and give Reset Session enough space for its full label.
- bug fix: Restore HUD dragging and Profit Tracker clicks on Minecraft 26.3.
- bug fix: Route text input to the focused inventory Profit Tracker search on Minecraft 26.3.
- bug fix: Fix rotating custom sky layers on Minecraft 26.3.
- bug fix: Show full HUD names, positions and scales in HUD Manager hover tooltips.
- bug fix: Remove the Dungeon Breaker charge display, quiz timer and Wither Cloak HUD settings.
- bug fix: Exclude container withdrawals from inventory profit, including when the menu closes between samples.
- bug fix: Count confirmed dungeon chest loot and show full item quantities in Profit Tracker.

## 3.4.1

- new feat: Add Prevent Closing Screens under QOL > Vanilla Fixes.
- bug fix: Keep damage numbers readable when entities overlap them.

## 3.4.0

- new feat: Choose off, self only or all players on the Crystal Hollows map.
- new feat: Refresh the Home quote on demand from the Welcome Back card.
- new feat: Customize pinned Home shortcuts separately in each edition.
- new feat: Show a cached random Hitokoto quote on the Home page.
- new feat: Add a welcome Home page with shortcuts and clearable recent modules in both editions.
- new feat: Add Auto Lasso under Cheating > Other to reel on the hunting prompt.
- new feat: Add the Crystal Hollows map with integrated structure and route scanning under Cheating > Other.
- new feat: Group vanilla tweaks under Vanilla Fixes and combine text and color replacement rules.
- new feat: Move Fonts and Animations to Appearance, add Hider to Nick Changer, and separate Hypixel Rank.
- bug fix: Enlarge Crystal Hollows structure markers and labels and add independent outline and opacity controls.
- bug fix: Apply route thickness and opacity to map dots and world outlines.
- bug fix: Use the current CustomSkyBlock chat colour for discoveries and party notices.
- bug fix: Store integrated settings under CustomSkyBlock and align bundled modules, resources and menus with the client.
- bug fix: Sort module lists alphabetically within each category.
- bug fix: Move and resize the Crystal Hollows map in the CustomSkyBlock HUD Editor.
- bug fix: Resolve bundled module settings from the CustomSkyBlock config directory.
- bug fix: Avoid rebuilding unchanged nickname gradient previews and remeasuring short UI paragraphs.
- bug fix: Reuse empty accessory settings and parse remote accessory slots once per update.
- bug fix: Update only the affected Fairy Grotto marker when new jasper chunks are found.
- bug fix: Limit realtime position relay queries to publishers in the viewer's world.
- bug fix: Support Minecraft formatting codes in custom nicknames.
- bug fix: Share one chunk scan between the map and World Scanner and group both under Other.
- bug fix: Reduce legacy item catalog size and repeated work when drawing damage numbers and player names.

## 3.3.1

- new feat: Skip a specific release from the update prompt while keeping future update checks enabled.
- bug fix: Remove the bundled Bobby chunk cache and its settings.

## 3.3.0

- new feat: Prefer direct peer connections for sword blocking, with UDP and WebSocket fallback.
- new feat: Drag HUD elements directly from the HUD Manager position editor.
- bug fix: Keep home-server appearance settings synchronized across direct and relayed connections.
- bug fix: Honor manual blocking UDP while keeping appearance sharing connected.
- bug fix: Preserve shared equipment when editing unrelated appearance fields.
- bug fix: Reduce repeated head catalog decoding, idle server wakeups and client download size.
- bug fix: Restore search results for static nickname colors, held skulls and glass settings.
- bug fix: Keep blocking on WebSocket while establishing a UDP connection.
- bug fix: Receive home appearance updates without reserving a relay for idle clients.
- bug fix: Release connections that close during registration without blocking other network cleanup.
- bug fix: Raise the blocking sword diagonally across the chest in third person with either hand.

## 3.2.1.1

- bug fix: Keep the remote sword guard steady during right-click interactions while preserving real attack swings.

## 3.2.1

- new feat: Add box selection and group dragging to the Cheating HUD Editor.
- new feat: Add a static chroma hue picker to Nick Changer.
- new feat: Add Interactive Map travel notifications.
- new feat: Refill decoys with Auto GFS.
- new feat: Add UUID-based armor dye commands to Pack Disabler.
- new feat: Prefetch the official SkyBlock pack manifest.
- new feat: Update Optifine Skies to Skyboxify 3.5 with texture filtering and optional preloading.
- new feat: Show SkyBlock item cooldowns with Ice Spray Wand support and configurable text.
- new feat: Position left-click and right-click cooldown text independently.
- new feat: Select text, background, or both for item cooldowns.
- new feat: Set the item cooldown background color independently.
- bug fix: Record Croesus loot only after the server confirms the chest claim.
- bug fix: Preserve unique route indices on restore and allow clearing route waits.
- bug fix: Wait for the Teleport Maze reward chest before moving to the exit.
- bug fix: Clear stale party and dungeon location state on disconnect.
- bug fix: Handle malformed dungeon module settings without interrupting config loading.
- bug fix: Correct pet and wardrobe shortcut handling.
- bug fix: Keep offline switches responsive and bound update checks and downloads with cancellable deadlines.
- bug fix: Restart Prism-launched games through their real entry point and detect immediate restart failures.
- bug fix: Retry transient update file locks and keep prepared updates waiting until Minecraft exits.
- bug fix: Shrink the item cooldown background as the cooldown runs down.
- bug fix: Render empty-hand blockhit swings on the hand holding the guard.
- bug fix: Apply the legacy third-person guard before the attack animation for a smooth blockhit swing.
- bug fix: Show shared held and worn item appearances without opening a player's profile.
- bug fix: Detect Gyrokinetic Wand left-click casts from mana feedback and distant ability sounds.
- bug fix: Keep shared equipment visible while its direct connection is healthy and refresh the authenticated fallback.
- bug fix: Keep shared positions updating when players move beyond entity range.
- bug fix: Recover missing Hypixel instance IDs from the SkyBlock sidebar and show how many shared positions are received.

## 3.2.0

- new feat: Default to light frosted glass at 80% opacity and migrate legacy themes once.
- new feat: Save and switch named SkyBlock level color presets.
- new feat: Save and switch Cheating configuration profiles.
- new feat: Display enabled modules on a customizable HUD.
- new feat: Show HUD names on hover in the HUD Editor.
- new feat: Show live values and accept hexadecimal colors in Module List Style.
- new feat: Choose which modules appear in the Module List HUD.
- new feat: Let the Module List HUD use the selected ClickGUI font.
- new feat: Add Chroma, enter and exit animations, shortest-first sorting, and scrollable visibility groups to the Module List HUD.
- new feat: Edit HUD positions in game with a movable style panel and a scale readout.
- new feat: Align HUD positions with an optional 5 px snapping grid.
- new feat: Start Auto Croesus from the Croesus menu.
- new feat: Edit Custom Triggers on a node canvas with item swapping, item use, and module actions.
- new feat: Bind inventory slots to the hotbar with Always, Hovered, and Never marker modes.
- new feat: Equip pets and change pages with configurable keyboard and mouse shortcuts.
- new feat: Add Loadout Keybinds with page navigation, slot swapping, and optional auto-equip and auto-close.
- new feat: Adjust Slayer boss nametag position and scale.
- new feat: Group Simon Says, Light Device, Arrow Align, and Auto I4 under Device with individual keybinds and migration for existing settings.
- new feat: Sync italic styling for the player's custom nickname.
- new feat: Add optional classic nametag rendering order and sharper antialiasing.
- bug fix: Respect the Background Blur setting independently of the glass theme.
- bug fix: Apply glass styling to expanded module settings, Wardrobe, Cape, Config Manager, and the HUD Editor.
- bug fix: Soften glass edges and smooth ClickGUI transitions and switch outlines.
- bug fix: Respect Hide My Name when replacing dungeon teammates with class names.
- bug fix: Make profile-load confirmation easier to see.
- bug fix: Animate the Cheating screen when opened by command.
- bug fix: Render Custom Triggers menus above the editor and use the selected ClickGUI font at proportional sizes.
- bug fix: Preserve the Ultrasequencer sequence when the board hides its tiles.
- bug fix: Center the SmolPeople front camera on the miniature player while preserving block collision.
- bug fix: Group Animation sliders by position, rotation, and swing.
- bug fix: Rename Auto Click to Auto Clicker in the Cheating interface.

## 3.1.2

- bug fix: Apply custom SkyBlock levels to chat prefixes with emblems and title tags.
- bug fix: Smooth the return of first-person item swings on Minecraft 26.3.
- bug fix: Reduce delays when refreshing the multiplayer server list or joining a server.
- bug fix: Remove the obsolete SkyBlock Accessory Bag scanner and reminders.

## 3.1.1

- new feat: Hide your own skin in Nick Hider with Steve, Alex, or an imported PNG, including the Tab portrait.
- new feat: Add a live coin offset to the SkyBlock Purse display.
- bug fix: Prevent IQAddons from stalling the render thread when loading spawner previews on Minecraft 26.3.

## 3.1.0

- new feat: Customize and share SkyBlock levels with tier presets and per-digit colors.
- new feat: Share item appearances and show the server limit in-game. The default is five.
- bug fix: Render color codes in Nick Hider self aliases.
- bug fix: Avoid conflicts with standalone HUD Manager and Baity motion blur.

## 3.0.4

- new feat: Add Auto I4 with precise aiming for single-arrow shortbows and optional rod, mask, and Spirit Leap actions.
- bug fix: Fix Tooltip Tweaks crashes when standalone Pack Disabler is installed.
- bug fix: Keep Corpse ESP working with standalone Pack Disabler installed.
- bug fix: Let CustomSkyBlock coexist with standalone Quoi without loading a second dungeon implementation.

## 3.0.3

- new feat: Replace Auto Clicker with Nebulune AutoClick and its whitelist commands.
- bug fix: Preserve manual clicks when AutoClick skips Dungeon Breaker.

## 3.0.2

- new feat: Add two-step resets to module settings.
- new feat: Add Nick Hider with custom aliases, dungeon class labels, and skin overrides.
- new feat: Add first-dragon death to Auto Leap in Cheating.
- bug fix: Sharpen custom taskbar icons on Windows in Minecraft 26.3.

## 3.0.1

- Keep automatic updates edition-specific and restore mouse capture after refocusing.
- Customize the window title and icon, with sharper pixel icons and restoration before the window opens.
- The Dungeon cheating module uses Quoi, with fixes for leap cooldowns and terminal timing.
- Improve Auto Routes skipping and Etherwarp, restart Water Board on re-entry, and fix duplicate enchantment lines.

## 3.0.0

- Rename to CustomSkyBlock, add `/csb` and `/customskyblock`, and reorganize the settings sidebar.
- Integrate Natural Motion Blur and Bobby from source, add zoom controls, and remove QoL access checks.
- Add dungeon, Slayer, and seasonal tools, module keybinds, and complete Auto Experiments settings.
- Speed up World Scanner and fix egg highlights, book combining, and inventory refills.

## 2.1.1

- Improve local font smoothing and bold rendering, and load glyphs on demand.
- Fix gradient chat rendering and apply background dimming to sign editors.
- Add long text support for signs and hanging signs.

## 2.1.0

- Open Experimental Features by default and move them under Settings.
- Add local capes, player blocklist menus, text replacement, and batch color saves.
- Add custom skies, HUD controls, freecam, inventory dimming, and game-wide font settings.
- Fix Hypixel pack recovery, peer appearance sync, and visual iron bars.

## 2.0.1

- Add animated SkyBlock head skins and per-item glint removal; fix animated-dye armor and inventory icons.
- Add 2D Drop and a rotatable player preview with visible depth scaling.
- Offer bundled-font and nofont builds with flavor-preserving updates.

## 2.0.0

- Redesign settings with themes, animations, search, Chinese and fonts; move Clear Results to the header.
- Add startup updates, skin overrides and missing-accessory lists.
- Separate party/location settings and prefer P2P appearance sync with relay fallback.
- Improve previews, stability and UI/map performance; substantial gains are not guaranteed.

## 1.8.7

- Fix Minecraft 26.3 refresh-rate compatibility.
- Match 26.3 swing timing and preserve native first-person player effects with creature models.
- Keep automatic room restoration out of edit undo history.

## 1.8.6

- Add all vanilla creature models, including bosses, with synchronized choices.
- Fit large creature previews and make all models searchable.
- Fix sheep head jitter when looking around.
- Remove the Player Size footer credit.

## 1.8.6-dev.2

- Fix sheep head jitter by preserving player rotation interpolation in creature proxies.

## 1.8.6-dev.1

- Add all vanilla creature models, including bosses, with matching server sync support.
- Fit large creature previews and include new models in settings search.

## 1.8.5

- Improve performance where possible; substantial gains are not guaranteed for every user.
- This optimization effort consumed approximately US$1,100 worth of Codex credits.
- If performance does not meet your expectations, please open an issue or stop using this mod.

## 1.8.5-dev.1

- Reduce rendering allocations, redundant scans and disabled-module work.
- Move synchronization decoding and configuration writes off the game thread.
- Fix settings search navigation and blocking style keywords.

## 1.8.4

- Add support for changing rank colors.

## 1.8.3

- Add searchable head skins with online metadata, saved textures and item / helmet rendering.
- Cache previews, head profiles and model checks; skip untouched item tracking and load only visible icons.
- Rename the Gameplay navigation group to SkyBlock.

## 1.8.2

- Add synced creature models and custom worn armor models and colors.
- Accept shorthand model IDs and save item edits with Done; allow server-command shortcut overrides.
- Use Hypixel island scopes, live accessory metadata and Skyblocker-style waypoint controls.
- Bound waypoint rendering, skip duplicate imports, delay Clear All confirmation and fix text crashes.

## 1.8.1

- Add a SkyBlock accessory tooltip with collected, upgrade, upgradable, downgrade and missing states after a complete Accessory Bag scan.
- Import Skyblocker's `waypoints.json` directly while preserving island groups and existing waypoints.

## 1.8.0

- Add waypoint groups, ordered routes and Skyblocker V1 import/export.
- Add command aliases, argument replacements, keyboard/mouse shortcuts and `/ccos`.
- Redesign settings with grouped navigation, an overview and responsive layouts.
- Reduce idle render allocations, repeated parsing and sharing work; budget large map refreshes.

## 1.6.0

- Reduce text, player-model and map-processing overhead.
- Add independent module switches and display-paced nickname animation.

## 1.5.4.6

- Add animated rainbow colors for Damage Splash.

## 1.5.4.5

- Default Snaplook to third-person back view.
- Hide transient HTTP 429 notifications and report persistent sync failures.

## 1.5.4.4

- Add hold-to-use Snaplook with configurable perspective and keybind.

## 1.5.4.3

- Prepare dungeon room edits and fixed boss layouts from dungeon entry.
- Add a Settings toggle for command hover previews.

## 1.5.4.2

- Add configurable Party Chat notification sounds.
- Keep map edits active during M7 dragon phases.

## 1.5.4.1

- Fix fishing countdowns being treated as damage numbers.
- Support four-part hotfix versions in update checks.

## 1.5.4

- Map Editor: Add a Refresh button to reload preset files without restarting.
- Fix Mod Menu options screen compatibility.

## 1.5.3

- Performance optimizations for large map edits, room loading and presets.
- Map Editor: Add Kuudra support and Force Kuudra.
- Settings: Add an update check toggle, enabled by default.

## 1.5.2

- Map Editor: Store compressed presets and room layouts in separate folders; migrate legacy JSON with exact backups and save only changed rooms.
- Add a searchable preset manager with save, load, rename and recoverable deletion.
- Automatically align room presets from detected blocks, including directional materials; keep FME imports compatible.
- Default forced singleplayer editing without a floor sidebar to the shared F7/M7 Boss layout.
- Add a local-only CCMap reader with material/coordinate search and editable JSON round trips at https://cc.toryhi.com/map.
- Skins: Raise the PNG limit to 10 MiB and the shared P2P upload cap to 8 Mbps.
- Batch negotiated skin chunks, avoid premature retries and keep position traffic on a separate budget.

## 1.5.1

- Performance optimizations.

## 1.5.1-beta.1 (test build)

- Map Editor: Stop scanning ordinary material replacements every frame.
- Map Editor: Index nearby ghost blocks and loaded containers; cache material states and avoid redundant room snapshots.

## 1.5.0

- Equipments: Add seated Mini-Me pets, shoulder selection and synced position adjustments.
- Skins: Add local PNG imports and optional direct sharing.
- Map Editor: Add bulk material replacement, FME imports, room saves and Freecam.
- Map Editor: Remove edit limits and fix freezes with large, dense replacements.
- Map Editor: Improve dungeon detection, special block support and glass rendering.
- GUI: Improve block palette performance.

## 1.4.3-beta.9 (test build)

- Map Editor: Remove block-count limits for replacements, room saves and presets.
- Map Editor: Stream large room saves and batch restored block origins.
- GUI: Reduce block palette draw calls and batch cell backgrounds before item icons.

## 1.4.3-beta.8 (test build)

- Map Editor: Add one-click material replacement for the current room or a selected region.
- Map Editor: Choose source and replacement blocks from the searchable palette; undo a whole batch in one step.

## 1.4.3-beta.7 (test build)

- Map Editor: Allow chests, special blocks and fluids in the block palette.
- Map Editor: Render virtual containers and preserve real container contents.
- Map Editor: Fix blockgui, blocks and import screens closing immediately after chat commands.
- Map Editor: Remove Cheating mode; all edits preserve real collision and mining.
- Map Editor: Fix missing neighboring faces and section occlusion behind glass and hidden blocks.

## 1.4.3-beta.6 (test build)

- Map Editor: Add Force Dungeon and scan nearby room centers outside the legacy grid.
- Map Editor: Fix automatic Catacombs detection when legacy score row IDs interrupt the location name.
- Map Editor: Share F7/M7 boss edits and migrate legacy layouts with backups.
- Map Editor: Log raw sidebar diagnostics with the map status command.

## 1.4.3-beta.5 (test build)

- Map Editor: Add FME-style mouse controls and a searchable block palette with favorites.
- Map Editor: Automatically save room edits and restore them across room rotations.
- Map Editor: Add a compact editing HUD and per-room reset.
- Map Editor: Import legacy FME room, floor and favorite configurations with preview and backups.

## 1.4.3-beta.4

- Map Editor: Fix Catacombs detection through proxy addresses and colored sidebars.
- Map Editor: Fix Shift-right-click placement and detached camera block picking.
- Map Editor: Keep blocked editor clicks local and add `/customcosmetics map status` diagnostics.

## 1.4.3-beta.3

- Map Editor: Add local-only Freecam with configurable flight speed and key binding.
- Freecam: Keep the player stationary, edit from the camera, and restore normal controls on exit.

## 1.4.3-beta.2

- Map Editor: Add material-only Legit edits, visual air blocks and optional client-collision Cheating mode.
- Map Editor: Add region editing, undo and rotated room presets.
- Equipments: Add synchronized position adjustments for each part.
- Skins: Add local PNG imports and optional direct P2P sharing, with bounded transfers and disconnect fallback.

## 1.4.3-beta.1

- Equipments: Add Mini-Me, a seated companion wearing your skin.
- Pets: Choose the left or right shoulder.
- Sharing: Preserve accessory colors in chams.

## 1.4.2

- Sharing: Fix chams textures when players have glowing outlines.
- Sync: Improve direct connection stability during brief packet loss.

## 1.4.1

- Damage Splash: Add customizable damage numbers, inspired by Baity.
- GUI: Add settings search.
- Sharing: Add location tracers.
- Sharing: Reduce position sync bandwidth and adapt movement smoothing.
- Sharing: Add vanilla nametag style.
- Sharing: Add chams for teammates and shared players.

## 1.4.0

- GUI: Add compact layouts and reorganize settings.
- Player Size: Include SmolPeople.
- Sharing: Add public and selected-player location sharing.
- Sharing: Add a nearby nametag hide distance.
- Sync: Improve connection reliability.

## 1.3.1

- Add a mod icon.

- Sync: Add local debug reports.

- Sync: Prioritize direct connections and improve fallback recovery.

- Fix Sodium compatibility for gradient text.

- Party: Add a names-only ESP style.

- Add local nickname, accessory and cape blocklists with nickname search and commands.

## 1.3.0

- New Feature: Party ESP and IRC For Party Members.

- Party: Add customizable tracers.

- Sync: Improve latency in mainland China.

- 目前没有足够的玩家测试同步功能，如发现问题，请提交 Issue 或联系 QQ：1612998346。

## 1.2.1

- Add support for Modern UI.

## 1.2.0

- New Feature: Accessories.

- Accessories: Add Pixel and Detailed collections.

- Accessories: Fix model clipping.

- Cape: Add system file picker and preserve cropped image detail.

- Cape: Fix preview after restarting the client.

## 1.1.1

- Cape: Fix preview and slow uploads.

- Player Size: Add synced X/Y/Z scaling.

- NickTweaks: Add segmented gradients.

- Item Cosmetics: Fix missing model textures.

- GUI: Add draggable scrollbars and move Cape above Sync.

- Cape: Support high-resolution atlases up to 2 MiB.

## 1.1.0

Add Custom Capes with local cropping, preview and online review.

## 1.0.3

NickTweaks: Add Shimmer Size and Interval.

Animations: Add blocking position, rotation and preview.

Add Offline Mode.

## 1.0.2

NickTweaks: Add color presets and customizable shimmer colors.

## 1.0.1

new feature: nicktweaks new theme

new feature: item customize

## 1.0.0

Custom Cosmetics **1.0.0 正式版**发布。

- **1.7 BlockHit**：格挡动作，支持安装模组的玩家之间同步显示。
- **Animations**：支持手持物品大小、位置、旋转和挥动调整。
- **SmolPeople 与 NickTweaks**：可爱的小人模型与自定义昵称，支持玩家间同步。移植自 Baity。

支持 **Minecraft 26.1.x / 26.2 / 26.3**，需 Java 25、Fabric Loader 0.19.5+ 和对应版本的 Fabric API。

格挡共享仅在 **Hypixel** 中生效，需安装 **Hypixel Mod API**。

**注意：请关闭其他模组的 Animation 功能，否则可能出现兼容性问题。**
