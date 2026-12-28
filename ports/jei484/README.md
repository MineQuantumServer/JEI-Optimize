# Just Enough Threads for JEI 19.76.1.484

本目录包含 NeoForge 21.1.269 的独立构建入口。请在本分支的原始检出状态下运行，保留 Stonecutter 默认的 Forge 源码标记。脚本在临时目录中选取根工程的 NeoForge 源码，再用这里的同名文件替换。旧版 IngredientFilterMixin 不参与编译。常规 Gradle 任务仍然构建原有版本。

目标为 Minecraft 1.21.1、Java 21、NeoForge 21.1.269、JEI 19.76.1.484。此构建的元数据限定了该 JEI 版本。可选集成面向 Mekanism 10.7.20.86 和格雷内嵌的 ModularUI 3.3.1-SNAPSHOT。安装时只启用一个 justenoughthreads JAR。

## 构建与测试

在 ports/jei484 目录使用 JDK 21 与 Python 3.8 或更高版本。执行以下命令，将两个参数分别替换为 JDK 根目录、完整的编译类路径。末尾的 test 表示在编译完成后执行全部测试。

```text
python -X utf8 rebuild.py "<JDK21>" "<JEI JAR>;<Mekanism JAR>;<mezz_config JAR>;<开发类路径>" test
```

Windows 的类路径分隔符为分号。前三个文件依次为 jei-1.21.1-neoforge-19.76.1.484、Mekanism-1.21.1-10.7.20.86 和 mezz_config-1.21.1-neoforge-0.7.6-standalone。开发类路径须提供 Mojang 映射的 Minecraft 1.21.1、NeoForge 21.1 API、ModularUI、Sponge Mixin、MixinExtras、ASM 和相关运行库。验证时编译使用缓存的 21.1.251 开发映射包，实际游戏加载器为 21.1.269。构建脚本读取本地依赖，不发布或上传。build 目录是输出目录，编译产生的临时 class 文件会自动清理。ZIP 时间戳会影响整包哈希。

## 主要改动

- JeiOptMixinPlugin 读取本机 JEI 类结构。检查了实际调用点、构造方法、参数、字段和返回值。关键签名缺失时使用 JEI 默认行为。
- 铁砧使用 IPlatformItemStackHelper 与物品栈，砂轮使用 Holder、IPlatformIngredientHelper 和带菜单的修理入口。仅限制 JEI 展示的代表项，保留配置中的数量设置与禁用开关。
- Mekanism 的注册入口改为 recipe_viewer.jei。营养液化机按输入数量、流体、数量、组件和返还物品分组，使用原始 Ingredient 谓词组合。若合并验证失败则保留原始 JEI 条目。
- IngredientFilterModernMixin 拦截启动期创建 ElementSearch 的实际位置。JeiBulkSearchMixin 在 createSearchable 内保留原生构建器，按客户端每刻预算填充，完成后刷新候选项。普通查询、运行时增删以及语言重载使用 JEI 原逻辑。JEI 已删除旧低内存选择器，现有代码验证新的构造和更新接口。
- 兼容 JEI 的 Lucene 存储。保留实验性独立提示词索引选项的原值。使用第三方搜索提供器时优先保留其中文和拼音规则。
- 启动阶段仅启用新版五个界面回调保护。ModularUI 读取尚未就绪的搜索框焦点时返回未聚焦，不阻止机器按键。物品栏刷新使用新版 markLayoutDirty。
- 合并后的测试集包含 17 个测试类。Tooltip269ContractTest 使用 JEI 和 Mekanism 的实际 JAR 检查接口是否匹配。
