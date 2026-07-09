# IrisNotes

一个个人博客系统，包含面向读者的访客站前端与 Spring Boot 后端。用户可注册登录、撰写 Markdown 博客、管理草稿与可见性、上传图片，访客可浏览最新文章与作者主页。

## 项目结构

```
irisnotes/
├── irisnotes-backend/    # 后端：Spring Boot 3 + MyBatis + MySQL + Redis
├── irisnotes-fontend/    # 前端：Vue 3 + Vite + Element Plus
└── doc/                  # 顶层设计文档
```

## 技术栈

### 后端 (`irisnotes-backend`)
- Java 21 / Spring Boot 3.3
- MyBatis + MySQL（数据）、Redis（缓存/验证码）
- JWT 鉴权（jjwt 0.12）
- Spring Mail（邮箱注册验证码）
- 本地文件存储（博客正文 Markdown、上传图片）

### 前端 (`irisnotes-fontend`)
- Vue 3 (`<script setup>`) + Vite 5
- Element Plus（按需自动引入）
- Vue Router 4 + Pinia
- Axios（统一 `Result` 拦截）
- Vditor（Markdown 编辑与渲染）

## 主要功能

- 用户注册（邮箱验证码）、登录、账号设置（昵称/头像/密码）
- 首页最新博客列表、作者主页（本人可见草稿+私有，访客仅见公开已发布）
- Markdown 博客编辑：保存草稿、发布、可见性切换、删除
- 图片上传（头像、正文插图）

## 快速开始

### 后端

前置：JDK 21、MySQL、Redis。

1. 建库并导入表结构：`irisnotes-backend/doc/schema.sql`
2. 配置敏感项：复制 `src/main/resources/application-secret.properties.template` 为 `application-secret.properties`，填入数据库账号密码与 JWT 密钥（该文件已被 gitignore 排除）：
   ```properties
   secret.datasource.username=root
   secret.datasource.password=你的数据库密码
   secret.jwt.secret=一段足够长的随机密钥
   ```
3. 创建 `src/main/resources/application-email.yml` 配置邮箱（该文件已被 gitignore，用于发送注册验证码）
4. 启动：
   ```bash
   cd irisnotes-backend
   ./mvnw spring-boot:run
   ```
   默认端口 `8080`。

### 前端

前置：Node.js 18+。

```bash
cd irisnotes-fontend
npm install
npm run dev
```
默认端口 `5173`，已配置 `/api` 与 `/static` 代理到后端 `8080`。

## 文档

- 顶层设计：`doc/`
- 后端设计：`irisnotes-backend/doc/`（数据库、用户模块、博客模块）
- 前端设计：`irisnotes-fontend/doc/`（前端架构、首页设计）

## 说明

- 敏感项（DB 密码、JWT 密钥）放在 `application-secret.properties`（已被 gitignore 忽略），仓库仅提供 `.template` 模板，请勿提交真实密钥。
- `irisnotes-backend/data/` 为运行时数据（上传文件、博客正文），已被 gitignore 忽略。
