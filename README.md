# Guide — 便民菜单（Paper 1.20.1）

`/guide` 发一个**特殊铃铛**，手持右键打开一个集成菜单，把服务器上常用的功能收在一个界面里：
服务器信息、合成配方、个人坐标、游戏知识、现实知识（元素周期表 / 历史 / 数学 / 地理）、
清理与性能、结构定位、传送请求、家园、经验商店。

- **服务端**：Paper 1.20.1（`api-version: 1.20`）
- **构建**：Maven，产物 `target/Guide-1.0.0.jar`
- **前置**：无（下面这些全是**软依赖**，装了才集成对应菜单，没装不影响启动）

```
softdepend: [ServerInfo, CraftGuide, SimpleTpa, SimpleHomes, EntityCleaner, StructureLocator, SkyLands]
```

---

## 指令

| 指令 | 说明 |
|---|---|
| `/guide` | 获取特殊铃铛 |
| `/guide menu` | 打开集成菜单 |
| `/guide bell` | 重新领取铃铛 |
| `/guide coords` | 查看自己当前坐标 |
| `/guide knowledge` | 知识库入口 |
| `/guide element` / `history` / `math` / `geography` | 直接跳到对应知识分页 |
| `/guide game` / `mc` / `ba` | 游戏知识（Minecraft / 蔚蓝档案） |
| `/guide tpa` / `homes` | 传送请求 / 家园（需 SimpleTpa / SimpleHomes） |
| `/guide cleaner` | 清理与性能面板（需 EntityCleaner） |
| `/guide shop` | 经验商店（`buy` / `license` / `pay` 子命令） |
| `/guide lang` | 切换界面语言 |
| `/guide reload` | 重载配置 |

别名：`/g`、`/bianmin`、`/menu`、`/cd`。

---

## 权限

| 节点 | 默认 | 说明 |
|---|---|---|
| `guide.*` | op | 全部权限 |
| `guide.use` | true | 主指令与帮助 |
| `guide.menu` | true | 打开集成菜单 |
| `guide.bell` | true | 领取铃铛 |
| `guide.bell.others` | op | 给别的玩家发铃铛 |
| `guide.coords` | true | 查看自己的坐标 |
| `guide.coords.others` | op | 查看别人的坐标 |
| `guide.knowledge` | true | 知识库 |
| `guide.tpa` / `guide.homes` / `guide.cleaner` / `guide.shop` | true | 对应子菜单 |
| `guide.reload` | op | 重载 |

---

## 结构

```
guide/
├─ command/GuideCommand.java    子命令分发
├─ gui/                         箱子菜单:GuideMenu / KnowledgeMenu / TpaMenu / HomesMenu / CleanerMenu
├─ hook/                        软依赖桥接:ServerInfo / CraftGuide / SimpleTpa / SimpleHomes / EntityCleaner / StructureLocator
├─ item/                        特殊物品:铃铛(BellItem)、鞘翅护甲(ArmorElytra)、特殊工具
└─ knowledge/                   知识库:元素周期表、历史、数学、地理、游戏条目
```

- **软依赖桥接**：每个 `*Hook` 都先 `Bukkit.getPluginManager().isPluginEnabled(...)` 再反射/直连，
  插件不在时对应按钮直接不渲染，而不是报错。
- **铃铛物品**：用 PDC 打标记，`BellListener` 只认带标记的钟；放进容器或对着空气右键都不会触发。
- **知识库**：`KnowledgeLoader` 从 `_i18n_*.yml` 与内置数据表加载，`ChatPager` 负责聊天栏分页输出。
- **国际化**：`_i18n_cmd.yml` / `_i18n_knowledge.yml` / `_i18n_misc.yml` 是待翻译清单，
  `_i18n_todo.txt` 记录了尚未覆盖的 148 条（其余是命令别名与数据值，不需要翻）。

---

## 参考项目

本插件为原创实现。集成思路参考了下列项目：

- [ChestCommands](https://dev.bukkit.org/projects/chestcommands) — 用箱子 GUI 做服务器功能入口的经典做法。
- [DeluxeMenus](https://www.spigotmc.org/resources/deluxemenus.11734/) — 菜单定义与权限逐项绑定的设计。
- [EssentialsX](https://essentialsx.net/) — `/tpa`、`/home` 等基础指令的语义，本插件通过 SimpleTpa / SimpleHomes 桥接。
- [PlaceholderAPI](https://www.spigotmc.org/resources/placeholderapi.6245/) — 菜单文本里占位符的替换方式。

工作区内配套项目：

- [ServerInfo](https://github.com/Lite-Galaxy3309/ServerInfo) — 服务器状态面板
- [CraftGuide](https://github.com/Lite-Galaxy3309/CraftGuide) — 配方查询菜单
- [EntityCleaner](https://github.com/Lite-Galaxy3309/EntityCleaner) — 清理与性能
- [StructureLocator](https://github.com/Lite-Galaxy3309/StructureLocator) — 结构定位
- [SkyLands-1.20.1](https://github.com/Lite-Galaxy3309/SkyLands-1.20.1) — 天域入口
