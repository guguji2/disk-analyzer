# DiskSight - Windows 磁盘空间分析器

基于 JavaFX 的 Windows 磁盘空间可视化分析工具，帮助用户快速定位磁盘空间占用来源，识别可清理文件。

## 功能模块

### 磁盘概览
- 显示所有磁盘分区的使用情况（已用/总量/剩余）
- 饼图可视化各磁盘占用比例
- 进度条颜色预警（>70% 黄色，>90% 红色）
- 每 30 秒自动刷新

### 目录分析
- 扫描指定磁盘的顶层目录，按大小排序
- 树形结构展开，懒加载子目录内容
- 显示每个目录的大小、文件数、修改时间、占比（进度条+百分比）
- 扫描完成后自动保存快照，用于变化追踪

### 大文件查找
- 按自定义阈值（默认 100MB）查找大文件
- 显示文件名、路径、大小、创建时间、修改时间

### 最近占用
- 扫描最近修改过的文件（可选 1 小时 / 24 小时 / 3 天 / 7 天 / 30 天）
- 可设置最小文件大小过滤
- **自动标记可安全删除的文件**，包括：
  - 临时文件（`.tmp` `.bak` `.swp`）
  - 日志文件（`.log`）
  - 编译产物（`.class` `.pyc` `.o`）
  - 缓存目录（`cache` `__pycache__` `node_modules`）
  - 构建产物（`build` `target` `dist`）
  - 崩溃转储（`.dmp`）
- 勾选"仅显示可删除"快速筛选
- 统计可删除文件总数和大小

### 变化追踪
- 对比两个扫描快照，查看目录大小变化
- 标注增长、缩小、新增、删除四种变化类型
- 柱状图展示 TOP 10 增长目录
- 一键对比最近两次扫描

### 常见垃圾检测
- 自动扫描已知垃圾路径：
  - 系统临时文件、Windows 更新缓存
  - 浏览器缓存（Chrome / Edge）
  - 开发工具缓存（npm / pip / Maven / Gradle / NuGet）
  - Docker 数据、休眠文件、页面文件

## 技术栈

- **Java 17** + **JavaFX 17.0.2**
- **Gson** 2.10.1（快照序列化）
- **Maven** 构建

## 运行方式

### 方式一：IDE 直接运行

在 IntelliJ IDEA 中将主类设置为 `com.disksight.Launcher`，直接运行。

### 方式二：Maven 打包

```bash
mvn clean package
java -jar target/DiskSight-1.0.0.jar
```

> 注意：主类为 `com.disksight.Launcher`（非 `App`），用于绕过 JavaFX 模块路径检查。

## 项目结构

```
src/main/java/com/disksight/
├── App.java                    # JavaFX Application 主类
├── Launcher.java               # 启动入口（绕过模块检查）
├── controller/
│   ├── MainController.java     # 主界面布局与标签页组装
│   ├── OverviewTab.java        # 磁盘概览
│   ├── DirAnalysisTab.java     # 目录分析
│   ├── LargeFilesTab.java      # 大文件查找
│   ├── RecentActivityTab.java  # 最近占用 + 可删除判定
│   ├── ChangeTrackTab.java     # 变化追踪
│   └── CommonWasteTab.java     # 常见垃圾检测
├── model/
│   ├── DiskInfo.java           # 磁盘信息
│   ├── DirEntry.java           # 目录/文件条目
│   ├── FileEntry.java          # 文件条目
│   ├── Snapshot.java           # 扫描快照
│   └── DiffResult.java         # 差异分析结果
├── service/
│   ├── DiskScanner.java        # 磁盘扫描服务
│   ├── SnapshotManager.java    # 快照持久化
│   ├── DiffAnalyzer.java       # 快照对比分析
│   └── WasteDetector.java      # 垃圾文件检测
└── util/
    ├── SizeFormatter.java      # 文件大小格式化
    └── TimeFormatter.java      # 时间格式化

src/main/resources/
└── style.css                   # 界面样式
```

## 系统要求

- Windows 10 / 11
- JDK 17+
