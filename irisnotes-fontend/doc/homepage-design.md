# 首页详细设计文档

## 1. 页面定位

首页是访客对 IrisNotes 的第一印象。核心任务是 **快速展示最新内容、引导用户进入阅读，并提供清晰的功能入口**。

关键词：简洁、留白、阅读感、快速触达。

---

## 2. 整体风格

| 维度 | 定义 |
| --- | --- |
| 调性 | 干净、文艺、克制。减少装饰元素，让文字成为主角 |
| 色彩 | 白色背景 + 品牌蓝 `#409EFF` 作为强调色；文字 `#303133` / 次要文字 `#909399` |
| 字体 | 系统默认无衬线（阅读正文字号 16px，标题 18-32px） |
| 间距 | 大段留白（Hero 区 48px 上下、卡片间距 16px、卡片内边距 20px） |
| 圆角 | 卡片 8px，按钮 4px（跟随 Element Plus 默认） |
| 阴影 | 卡片默认无阴影，hover 时出现轻微阴影 `0 2px 12px rgba(0,0,0,0.06)` |
| 暗色模式 | 一期不做，但 CSS 变量已按 `data-theme` 预留切换能力 |

---

## 3. 技术选型（首页相关）

| 分类 | 选型 | 用途 |
| --- | --- | --- |
| 框架 | Vue 3 `<script setup>` | 组合式 API |
| UI | Element Plus | Header 导航、Skeleton、Empty、Button |
| 路由 | Vue Router 4 | 卡片点击跳转文章页/作者页 |
| 请求 | Axios（`api/request.js`） | 拉取 `GET /api/blog/recent` |
| 图标 | Element Plus Icons（`User` / `ArrowRight` 等） | 登录入口、跳转箭头 |

---

## 4. 页面布局结构

```
┌─────────────────── AppHeader ───────────────────┐
│  [Logo] IrisNotes               [登录] 按钮      │  高 60px，sticky
├──────────────────────────────────────────────────┤
│                                                  │
│                 IrisNotes                        │  Hero 区
│              记录思考，分享知识                    │  文字居中，无背景图
│                                                  │
├──────────────────────────────────────────────────┤
│                                                  │
│  ┌── BlogCard ────────────────────────────────┐  │
│  │  ┌──────────┐  标题                        │  │
│  │  │  封面图   │  摘要（两行截断）...           │  │
│  │  │ 200×130  │  作者 · 1.2k 阅读 · 99 赞 · 日期│  │
│  │  └──────────┘                              │  │
│  └────────────────────────────────────────────┘  │
│                                                  │
│  ┌── BlogCard ────────────────────────────────┐  │
│  │  ...                                       │  │
│  └────────────────────────────────────────────┘  │
│                                                  │
│  ...  共 10 条（固定数量，暂不翻页）                │
│                                                  │
├─────────────────── AppFooter ────────────────────┤
│              IrisNotes © 2026                     │
└──────────────────────────────────────────────────┘
```

> 首页不设分页。只展示最新 10 篇，核心目标是让读者"立刻看到内容，点进去阅读"。更多内容去作者主页或搜索（二期）查找。

---

## 5. 功能入口列表

| 序号 | 入口 | 位置 | 触发方式 | 目标 | 前置条件 |
| --- | --- | --- | --- | --- | --- |
| 1 | Logo/站名 | Header 左侧 | 点击 | 回到首页 `/` | 无 |
| 2 | **登录按钮** | Header 右侧 | 点击 | 跳转登录页 `/login`（或弹出登录弹窗） | 未登录时显示 |
| 3 | 用户头像+昵称 | Header 右侧 | 点击 | 下拉菜单（我的主页 / 退出登录） | 已登录时显示 |
| 4 | 博客卡片（整卡） | 内容区列表 | 点击 | 跳转文章详情 `/article/:id` | 无 |
| 5 | 博客卡片-作者名 | 卡片底部 meta 区 | 点击 | 跳转作者主页 `/author/:id` | 无 |
| 6 | 博客卡片-封面 | 卡片左侧 | 点击 | 同入口 4（跳转文章详情） | 有封面时显示 |

### 登录入口详细说明

- **未登录态**：Header 右侧显示「登录」文字按钮（`el-button text` 风格，品牌蓝色）。
- **点击「登录」**：一期可先弹出 `el-dialog` 登录弹窗（账号+密码），调用 `POST /api/user/login`，成功后写入 Pinia auth store。
- **已登录态**：Header 右侧替换为用户头像（小圆）+ 昵称，点击弹出下拉菜单：
  - 「我的主页」→ `/author/:myId`
  - 「退出登录」→ 清空 token，恢复未登录态
- 若后端登录接口未就绪，登录按钮保留但点击时 `ElMessage.info('登录功能即将上线')`，不阻塞页面。

---

## 6. 数据流

```
HomeView.vue (onMounted)
    │
    ├── loading = true        → 页面展示 Skeleton（el-skeleton × 10 行）
    │
    ├── GET /api/blog/recent
    │       │
    │       ├── 成功 (code=0)  → blogs = data
    │       │                    loading = false → BlogList 渲染卡片列表
    │       │
    │       └── 失败/异常      → blogs = []
    │                            loading = false → BlogList 展示 Empty
    │
    └── 用户交互 → 路由跳转
```

### 接口定义

```
GET /api/blog/recent
Response: Result<List<BlogCardDTO>>

BlogCardDTO {
  id:          number      // 文章 ID
  title:       string      // 标题
  summary:     string      // 摘要
  cover:       string?     // 封面 URL，可为空
  authorId:    number      // 作者 ID
  authorName:  string      // 作者昵称
  viewCount:   number      // 浏览量
  likeCount:   number      // 点赞量
  createTime:  string      // 发布时间 ISO8601
}
```

---

## 7. 组件拆分与职责

```
HomeView.vue                    # 页面容器：数据获取 + 布局
├── AppHeader.vue               # 全局顶栏（sticky）
│   ├── Logo (router-link to /)
│   ├── [未登录] 登录按钮
│   └── [已登录] 用户头像 + 下拉菜单
├── Hero 区                     # 内联在 HomeView 中，纯文字，无独立组件
└── BlogList.vue                # 博客列表容器（接收 blogs[] + loading）
    ├── [loading] el-skeleton × 多条
    ├── [empty]  el-empty description="还没有文章，敬请期待"
    └── [data]   BlogCard.vue × N
                    ├── 封面图（el-image，覆盖物模式下无封面时不显示）
                    ├── 标题
                    ├── 摘要（2 行截断，-webkit-line-clamp）
                    └── meta 条：作者名 · 阅读量 · 点赞量 · 日期
```

### 各组件输入/输出

| 组件 | Props | Emits |
| --- | --- | --- |
| `BlogList` | `blogs: BlogCardDTO[]`, `loading: boolean` | `@click-item(blog)` → 跳转文章; `@click-author(blog)` → 跳转作者 |
| `BlogCard` | `blog: BlogCardDTO` | `@click` → 整卡点击; `@click-author` → 作者名点击 |
| `AppHeader` | （从 Pinia authStore 注入） | 无（内部处理路由跳转） |

---

## 8. 状态设计

### 8.1 页面级状态

| 状态 | 条件 | 展示 |
| --- | --- | --- |
| **加载中** | `loading === true` | Hero 区正常显示 + 卡片区 3 组 `el-skeleton`（rows=3，带图片占位） |
| **空内容** | `!loading && blogs.length === 0` | Hero 区正常显示 + `<el-empty>` |
| **正常数据** | `!loading && blogs.length > 0` | 完整卡片列表 |
| **请求异常** | `catch` 分支 | `blogs` 置为 `[]` → 走空内容展示 + 顶部 `ElMessage.error` 提示 |

> 设计原则：Hero 区在任何状态下都显示，保持品牌感。只有卡片区随数据状态变化。

### 8.2 登录态（Header 中）

| 状态 | 条件 | 展示 |
| --- | --- | --- |
| **未登录** | `authStore.token` 为空 | 显示「登录」按钮 |
| **已登录** | `authStore.token` 非空 | 显示头像 + 昵称，点击下拉菜单 |

---

## 9. 响应式策略

| 断点 | 布局调整 |
| --- | --- |
| ≥1024px | 内容区 `max-width: 1080px` 居中；卡片左右排列（封面 200px + 正文 flex 1） |
| 768px ~ 1023px | 内容区 `max-width: 90vw`；卡片封面缩小为 160px |
| <768px | 内容区全宽 `padding: 0 16px`；卡片改为上下排列（封面上方，宽度 100%，高度 auto）；Hero 区字号缩小 |
| <480px | 卡片封面可隐藏（仅移动端无封面时，纯文字卡片）；meta 条换行 |

---

## 10. 交互细节

| 交互 | 实现 |
| --- | --- |
| 卡片 hover | `box-shadow` 轻微上浮 + `transition: 0.2s` |
| 作者名 hover | 颜色从品牌蓝变浅，cursor: pointer |
| 封面缺省 | 无 `blog.cover` 时直接不渲染封面区域，卡片左对齐 |
| 点击反馈 | 路由跳转（SPA 内无刷新），浏览器回退正常 |
| 数字格式化 | ≥10000 显示 `1.2w`，≥1000 显示 `1.2k`；日期 `YYYY-MM-DD` |

---

## 11. 依赖与前置条件

- 后端需提供 `GET /api/blog/recent` 接口，返回最新 10 篇公开博客。
- 登录功能依赖 `POST /api/user/login`（一期可先用占位提示，不阻塞页面）。
- 暂无搜索、分类筛选、标签云等入口（二期迭代）。

---

## 12. 开发检查清单

- [ ] AppHeader：Logo + 登录按钮（未登录）/ 头像下拉（已登录）
- [ ] Hero 区：站点名称 + 一句话简介
- [ ] BlogList：loading / empty / data 三态
- [ ] BlogCard：封面可选、摘要 2 行截断、作者可点击
- [ ] 数字/日期格式化工具函数
- [ ] 响应式：≥1024 / 768-1023 / <768 三档
- [ ] 接口联调 `GET /api/blog/recent`
- [ ] 登录弹窗/页面（一期可选）
