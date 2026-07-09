# IrisNotes 前端设计文档（访客站）

技术栈：Vue 3 + Vite + Element Plus + Pinia + Vue Router + Axios + Vditor
定位：**访客站**——面向读者的公开阅读端。首页展示最新博客、文章阅读页、作者主页。
（写作/管理后台为后续独立子项目，本文不含。）

---

## 1. 技术选型

| 分类 | 选型 | 说明 |
| --- | --- | --- |
| 框架 | Vue 3 (`<script setup>`) | 组合式 API |
| 构建 | Vite 5 | 快、热更新 |
| UI 库 | Element Plus | 布局、导航、卡片、分页、消息提示 |
| 路由 | Vue Router 4 | 页面路由 |
| 状态 | Pinia | 轻量状态（用户登录态、可选） |
| 请求 | Axios | 封装拦截器，统一处理 `Result` |
| Markdown | Vditor | 文章正文渲染（`Vditor.preview`），代码高亮/目录 |
| 样式 | SCSS + CSS 变量 | 主题色、暗色模式预留 |

> 访客站以「读」为主，登录仅用于点赞/收藏等互动（可选，后端接口就绪后接入）。

---

## 2. 目录结构

```
irisnotes-fontend/
├── index.html
├── package.json
├── vite.config.js            # 别名 @、开发代理 /api -> 后端 8080
├── .env.development          # VITE_API_BASE=/api
├── .env.production           # VITE_API_BASE=https://your-domain/api
└── src/
    ├── main.js               # 挂载 app、Element Plus、router、pinia
    ├── App.vue               # 根组件，<router-view/>
    ├── router/
    │   └── index.js          # 路由表
    ├── api/
    │   ├── request.js        # axios 实例 + 拦截器（统一 Result 处理）
    │   ├── blog.js           # 博客相关接口
    │   └── user.js           # 用户/作者相关接口
    ├── stores/
    │   └── auth.js           # 登录态（token、用户信息）Pinia
    ├── layouts/
    │   └── DefaultLayout.vue # 顶部导航 + 内容区 + 页脚
    ├── views/
    │   ├── HomeView.vue      # 首页：最新博客列表
    │   ├── ArticleView.vue   # 文章详情：正文渲染
    │   ├── AuthorView.vue    # 作者主页：作者信息 + 作品分页
    │   └── NotFound.vue      # 404
    ├── components/
    │   ├── BlogCard.vue      # 博客卡片（列表项）
    │   ├── BlogList.vue      # 博客列表 + 分页
    │   ├── MarkdownViewer.vue# 基于 Vditor 的只读渲染
    │   ├── AuthorMeta.vue    # 作者信息条（头像/昵称/统计）
    │   └── AppHeader.vue / AppFooter.vue
    ├── utils/
    │   ├── format.js         # 时间/数字格式化
    │   └── constants.js
    └── styles/
        ├── index.scss        # 全局样式、变量
        └── variables.scss    # 主题色变量
```

---

## 3. 路由设计

| 路径 | 名称 | 组件 | 说明 |
| --- | --- | --- | --- |
| `/` | home | HomeView | 首页，最新 10 篇 |
| `/article/:id` | article | ArticleView | 文章详情 |
| `/author/:id` | author | AuthorView | 作者主页 + 作品列表 |
| `/:pathMatch(*)*` | notFound | NotFound | 404 |

全部挂在 `DefaultLayout` 下（共享顶栏/页脚）。访客站默认无需登录守卫；私有/草稿文章后端会返回 2003，前端提示「无权访问」。

---

## 4. 页面设计

### 4.1 首页 `HomeView`
- 顶部 Hero/站点标题（简单 Banner）。
- 主体：博客卡片列表（`BlogList` + `BlogCard`），数据来自 `GET /api/blog/recent`（固定 10 条）。
- 卡片展示：封面、标题、摘要、作者昵称、浏览量、点赞量、发布时间。
- 点击卡片 → `/article/:id`；点击作者 → `/author/:id`。

布局示意：
```
┌─────────── AppHeader（Logo | 站名 | (登录) ）───────────┐
│  Hero: 站点标题 / 一句话简介                             │
│  ┌───────────── 博客卡片 ─────────────┐                 │
│  │ [封面]  标题                        │                 │
│  │         摘要...                     │                 │
│  │         作者 · 浏览 100 · 赞 10 · 日期│                │
│  └────────────────────────────────────┘  (×10)          │
└──────────────── AppFooter ─────────────────────────────┘
```

### 4.2 文章详情 `ArticleView`
- 路由参数 `id`，`GET /api/blog/:id` 拉全字段 + 正文。
- 头部：标题、作者（可点进主页）、发布时间、浏览/点赞/收藏数。
- 正文：`MarkdownViewer` 用 Vditor 渲染 markdown（代码高亮、右侧目录 outline）。
- 交互（可选，后端就绪后）：点赞/收藏按钮（需登录，未登录引导登录）。
- 异常：`2001` → 展示「文章不存在」；`2003` → 「无权访问（私有/草稿）」。

### 4.3 作者主页 `AuthorView`
- 路由参数 `id`（authorId）。
- 顶部作者信息条 `AuthorMeta`：`GET /api/user/:id`（头像、昵称、加入时间）。
- 主体：该作者作品分页列表，`GET /api/blog/author/:id?page=&size=`。
- 访客视角仅显示公开已发布作品（后端已控制）。
- Element Plus `el-pagination` 翻页。

### 4.4 404 `NotFound`
- 简单占位 + 返回首页按钮。

---

## 5. API 封装

### 5.1 axios 实例（`api/request.js`）
- `baseURL = import.meta.env.VITE_API_BASE`。
- 请求拦截：有 token 则加 `Authorization: Bearer <token>`。
- 响应拦截：解包后端统一 `Result { code, message, data }`：
  - `code === 0` → 返回 `data`。
  - `code === 1401` → 清登录态，提示重新登录。
  - 其他非 0 → `ElMessage.error(message)` 并 reject。
  - HTTP 层错误（网络/5xx）→ 统一「网络异常」提示。

```js
// 伪代码
service.interceptors.response.use(resp => {
  const { code, message, data } = resp.data
  if (code === 0) return data
  if (code === 1401) { authStore.logout(); }
  ElMessage.error(message || '请求失败')
  return Promise.reject(new Error(message))
})
```

### 5.2 接口清单（`api/blog.js` / `api/user.js`）

| 方法 | 接口 | 对应后端 |
| --- | --- | --- |
| `getRecentBlogs()` | 首页最新 | `GET /api/blog/recent` |
| `getBlogDetail(id)` | 文章详情 | `GET /api/blog/:id` |
| `getAuthorBlogs(authorId, page, size)` | 作者作品分页 | `GET /api/blog/author/:id` |
| `getUserInfo(userId)` | 作者信息 | `GET /api/user/:id` |
| `login(account, password)` | 登录(可选) | `POST /api/user/login` |

> 依赖提醒：`GET /api/user/:id`（作者信息）在后端 user 模块设计中标记为「需登录」，
> 访客站作者主页需要它**对访客公开**（至少返回昵称/头像/创建时间）。建议后端放开该接口或提供公开版。

---

## 6. 状态管理（Pinia）

访客站状态很轻，只需一个 `auth` store（若做互动登录）：
```
stores/auth.js
  state: { token, userInfo }
  actions: { login(), logout(), loadFromStorage() }
  持久化: localStorage 存 token
```
未做互动前，可先不启用登录，页面纯只读。

---

## 7. Markdown 渲染（Vditor）

`MarkdownViewer.vue`：
```vue
<script setup>
import Vditor from 'vditor'
import 'vditor/dist/index.css'
import { onMounted, ref, watch } from 'vue'
const props = defineProps({ content: String })
const el = ref(null)
const render = () => Vditor.preview(el.value, props.content || '', {
  hljs: { enable: true, lineNumber: true },
  anchor: 1,
})
onMounted(render)
watch(() => props.content, render)
</script>
<template><div ref="el" class="markdown-body"></div></template>
```
- 只读渲染用 `Vditor.preview`（不引入完整编辑器，包更小）。
- 支持代码高亮、标题锚点；目录 outline 可用 Vditor 的 outline 选项。

---

## 8. 样式与布局

- 整体：居中内容列（max-width ~ 860px 阅读区 / 1080px 列表区），留白干净。
- 主题色变量集中在 `styles/variables.scss`（主色、文字色、边框、圆角）。
- 响应式：≥1024 桌面双栏留白，<768 单列；卡片 flex 自适应。
- 预留暗色模式：根节点 `data-theme`，Vditor `mode` 跟随切换（二期）。

---

## 9. 工程配置

`vite.config.js` 关键：
```js
import { fileURLToPath, URL } from 'node:url'

export default defineConfig({
  resolve: { alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) } },
  server: {
    port: 5173,
    proxy: { '/api': { target: 'http://127.0.0.1:8080', changeOrigin: true } }
  }
})
```
`.env.development`：`VITE_API_BASE=/api`（走 Vite 代理，免跨域）。
`.env.production`：`VITE_API_BASE=https://your-domain/api`。

依赖（package.json 主要项）：
```
dependencies: vue, vue-router, pinia, axios, element-plus, vditor
devDependencies: vite, @vitejs/plugin-vue, sass, unplugin-auto-import, unplugin-vue-components
```
> `unplugin-auto-import` + `unplugin-vue-components` 实现 Element Plus 按需自动引入。

---

## 10. 开发顺序建议

1. 初始化：`npm create vite@latest`（Vue 模板）→ 装依赖 → 配 alias/代理/Element Plus 按需。
2. 搭 `DefaultLayout` + 路由骨架 + 404。
3. `api/request.js` 封装 + 接口文件。
4. 首页 `HomeView`（`BlogCard`/`BlogList`）联调 `/api/blog/recent`。
5. 文章页 `ArticleView` + `MarkdownViewer`（Vditor）。
6. 作者页 `AuthorView` + 分页。
7. 样式打磨、响应式、（可选）登录与点赞收藏互动。

---

## 11. 待确认
1. 后端 `GET /api/user/:id` 是否对访客公开（作者主页需要）？
2. 是否需要点赞/收藏互动（需登录 + 后端补 like/collect 接口）？一期可先纯阅读。
3. 站点是否需要暗色模式、分类/标签筛选入口（二期）？
