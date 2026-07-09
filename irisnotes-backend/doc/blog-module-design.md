# 博客模块设计文档

依赖：Spring Boot + MySQL + Redis + 本地文件存储
表：`t_blog`、`t_category`、`t_tag`、`t_blog_tag`、`t_blog_like`、`t_blog_collect`（见 `doc/database-design.md`）

## 1. 设计约定

### 1.1 正文存储（一期本地文件）
- 正文 markdown 不入库，存本地文件；`t_blog.content_path` 存**相对路径**。
- 存储根目录：`irisnotes.storage.local-root`（默认 `./data/blog`）。
- 抽象接口 `ContentStorageService`，一期本地实现 `LocalContentStorageServiceImpl`，二期换 MinIO/S3 仅换实现类：
  ```
  String create(String path);              // 创建空文件，返回相对路径
  String read(String path);                // 读取全文
  void write(String path, String content); // 全量覆盖写
  void delete(String path);                // 删除文件（可选，逻辑删除时保留）
  ```

### 1.2 文件名 / 路径生成规则
创建时按 `title + 时间戳` 生成，避免冲突与非法字符：
- `slug = sanitize(title)`：去除/替换非法字符（保留中英数字与 `-`），截断到 50 字符。
- `ts = System.currentTimeMillis()`。
- 相对路径：`{authorId}/{slug}-{ts}.md`，示例 `10001/hello-world-1730880000000.md`。
- 该相对路径写入 `content_path`。

### 1.3 状态模型
- `status`：0 草稿 / 1 已发布。新建默认 **0 草稿**。
- `is_public`：0 私有 / 1 公开。新建默认 **0 私有**。
- 首页/作者页对外展示条件：`deleted=0 AND status=1 AND is_public=1`（本人查看自己可见全部）。

### 1.4 归属校验
- 所有写操作（更新/状态/删除）从 JWT 取 `userId`，比对 `t_blog.author_id`。
- 不一致抛 `BLOG_NO_PERMISSION(2003)`；博客不存在抛 `BLOG_NOT_FOUND(2001)`。
- 统一封装 `Blog loadOwnedBlog(Long blogId, Long userId)`：查存在 + 未删除 + 归属，三合一。

### 1.5 防御性编程
- 入参 `@Valid` 校验；`id`、`content` 非空。
- 写文件与写库要保证一致性：**先建/写文件成功，再写库**；库操作失败时回滚（删除刚建的文件）或记录补偿日志。
- `content` 大小限制（如 ≤ 1MB），防止超大写入。
- 路径拼接防目录穿越（拒绝 `..`、绝对路径）。

---

## 2. 接口设计

基础路径：`/api/blog`

| # | 功能 | Method | Path | 鉴权 | 归属校验 |
| --- | --- | --- | --- | --- | --- |
| 1 | 创建博客 | POST | `/api/blog` | 是 | - |
| 2 | 全量更新正文 | PUT | `/api/blog` | 是 | 是 |
| 3a | 修改可见性 | PATCH | `/api/blog/{id}/visibility` | 是 | 是 |
| 3b | 提交草稿(发布) | PATCH | `/api/blog/{id}/publish` | 是 | 是 |
| 4 | 删除博客 | DELETE | `/api/blog/{id}` | 是 | 是 |
| 5 | 查看博客详情 | GET | `/api/blog/{id}` | 视情况 | - |
| 6a | 首页最新10条 | GET | `/api/blog/recent` | 否 | - |
| 6b | 作者作品列表 | GET | `/api/blog/author/{authorId}` | 视情况 | - |

---

### 1. 创建博客 `POST /api/blog`

仅需标题，创建 DB 条目 + 空正文文件。

请求：
```json
{ "title": "我的第一篇博客" }
```
校验：`title` 非空、长度 1-150。

流程：
1. 从 JWT 取 `authorId`。
2. 生成 `content_path = {authorId}/{slug(title)}-{ts}.md`。
3. `contentStorageService.create(content_path)` 创建空文件。
4. 插入 `t_blog`：`title`、`content_path`、`author_id`、`status=0`、`is_public=0`、
   `view/like/collect=0`、`create_time=update_time=now`、`deleted=0`。
5. 若插库失败，删除刚建文件（补偿）。
6. 返回新博客 `id`。

响应：`{ "code": 0, "data": { "id": 5001 } }`

错误码：`1006` 参数校验失败 / `2005` 文件创建失败。

---

### 2. 全量更新正文 `PUT /api/blog`（需登录 + 归属）

前端定时（默认 5 分钟，可配置）或手动触发，全量提交正文覆盖。

请求：
```json
{
  "id": 5001,
  "content": "# 正文 markdown 全文",
  "title": "可选-修改标题",
  "summary": "可选-摘要",
  "cover": "可选-封面URL",
  "categoryId": 12
}
```
校验：`id` 非空；`content` 非空、长度 ≤ 1MB；其余可选。

流程：
1. `loadOwnedBlog(id, userId)` 校验存在 + 归属。
2. `contentStorageService.write(blog.contentPath, content)` 全量覆盖写文件。
3. 动态更新 `t_blog` 元数据字段（title/summary/cover/category_id，传了才更新），
   并更新 `update_time`。
4. 失效缓存 `blog:detail:{id}`。

响应：`{ "code": 0, "message": "保存成功" }`

错误码：`2001` 博客不存在 / `2003` 无权限 / `2004` 内容过大 / `2006` 文件写入失败。

> 说明：正文走文件全量覆盖；元数据走库。前端自动保存与手动保存共用此接口。

---

### 3a. 修改可见性 `PATCH /api/blog/{id}/visibility`（需登录 + 归属）

请求：
```json
{ "isPublic": 1 }
```
流程：
1. `loadOwnedBlog(id, userId)`。
2. `UPDATE t_blog SET is_public=?, update_time=now WHERE id=? AND author_id=? AND deleted=0`。
3. 失效缓存。

响应：`{ "code": 0, "message": "可见性已更新" }`

错误码：`2001` / `2003` / `1006`。

### 3b. 提交草稿(发布) `PATCH /api/blog/{id}/publish`（需登录 + 归属）

将草稿状态改为已发布（`status 0 -> 1`）。

流程：
1. `loadOwnedBlog(id, userId)`。
2. 校验当前为草稿（`status=0`），否则幂等返回。
3. `UPDATE t_blog SET status=1, update_time=now WHERE id=? AND author_id=? AND deleted=0`。

> 可见性与发布状态独立：发布后仍可为私有（`is_public=0`）。是否随发布自动公开由前端选择调用 3a。

响应：`{ "code": 0, "message": "已发布" }`

错误码：`2001` / `2003`。

---

### 4. 删除博客 `DELETE /api/blog/{id}`（需登录 + 归属）

逻辑删除，正文文件保留（便于恢复；物理清理走后续定时任务）。

流程：
1. `loadOwnedBlog(id, userId)`。
2. `UPDATE t_blog SET deleted=1, update_time=now WHERE id=? AND author_id=? AND deleted=0`。
3. 失效缓存。

响应：`{ "code": 0, "message": "已删除" }`

错误码：`2001` / `2003`。

---

### 5. 查看博客详情 `GET /api/blog/{id}`

返回博客全部属性 + 正文。

访问控制：
- 公开且已发布（`status=1 AND is_public=1`）：任何人可看。
- 私有 / 草稿：仅作者本人（带有效 JWT 且 `userId==author_id`）可看，否则 `2003`。

流程：
1. 查 `t_blog`（`deleted=0`），不存在 `2001`。
2. 访问控制校验。
3. `content = contentStorageService.read(content_path)` 读正文。
4. 浏览量 +1（简单实现：`UPDATE view_count = view_count + 1`；本人查看可不计，一期先都计）。
5. 组装返回。

响应：
```json
{
  "code": 0,
  "data": {
    "id": 5001,
    "title": "我的第一篇博客",
    "summary": "摘要",
    "cover": "url",
    "authorId": 10001,
    "categoryId": 12,
    "viewCount": 100,
    "likeCount": 10,
    "collectCount": 5,
    "isPublic": 1,
    "status": 1,
    "createTime": "2026-01-01T10:00:00",
    "updateTime": "2026-01-02T12:00:00",
    "content": "# 正文 markdown 全文"
  }
}
```
错误码：`2001` 博客不存在 / `2003` 无权限。

---

### 6a. 首页最新10条 `GET /api/blog/recent`

固定返回最新 10 条公开已发布博客（列表页，不含正文）。

SQL：
```sql
SELECT ... FROM t_blog
WHERE deleted=0 AND status=1 AND is_public=1
ORDER BY create_time DESC
LIMIT 10;
```
响应 `data` 为博客摘要列表（`id,title,summary,cover,authorId,viewCount,likeCount,createTime`）。

### 6b. 作者作品列表 `GET /api/blog/author/{authorId}`

作者主页展示其作品，分页。

请求参数：`?page=1&size=10`（可选，默认 1/10）。

访问控制：
- 访客 / 他人：仅返回该作者的公开已发布博客。
- 本人（`userId==authorId`）：返回全部（含私有、草稿），便于管理。

SQL（他人视角）：
```sql
SELECT ... FROM t_blog
WHERE deleted=0 AND author_id=? AND status=1 AND is_public=1
ORDER BY create_time DESC
LIMIT ?, ?;
```
响应：分页结构
```json
{
  "code": 0,
  "data": {
    "total": 23,
    "page": 1,
    "size": 10,
    "list": [ { "id": 5001, "title": "...", "summary": "...", "createTime": "..." } ]
  }
}
```
错误码：`1009` 用户不存在（可选校验）。

> 二期：`recent` 与关键词检索接入 ES；一期作者筛选走 `idx_author` 索引即可。

---

## 3. 错误码汇总（博客模块 20xx）

| code | 说明 |
| --- | --- |
| 2001 | 博客不存在 |
| 2003 | 无操作权限（非本人博客） |
| 2004 | 正文内容过大 |
| 2005 | 正文文件创建失败 |
| 2006 | 正文文件写入/读取失败 |

（通用码沿用用户模块：0 成功、1006 参数校验失败、1401 未登录、1500 系统异常）

---

## 4. Redis Key（博客相关）

| Key | 类型 | 说明 | TTL |
| --- | --- | --- | --- |
| `blog:detail:{id}` | String(JSON) | 博客详情（含元数据，正文可不缓存） | 30 min |
| `blog:view:{id}` | String | 浏览量自增缓冲（二期启用，定时回写） | - |

一期浏览量直接 `UPDATE`；二期改 Redis 缓冲降低写压力。

---

## 5. 分层与类规划（建议）

```
controller/BlogController
service/BlogService (+ impl)
service/ContentStorageService (+ LocalContentStorageServiceImpl)
mapper/BlogMapper                    # 含 updateSelective / 分页查询 / recent
entity/Blog
dto/req/{CreateBlogReq, UpdateBlogReq, VisibilityReq}
dto/resp/{BlogDetailResp, BlogSummaryResp, PageResp<T>}
util/SlugUtil                        # title -> slug
```

关键方法：
- `BlogService.create(userId, title)`
- `BlogService.fullUpdate(userId, UpdateBlogReq)`
- `BlogService.changeVisibility(userId, id, isPublic)`
- `BlogService.publish(userId, id)`
- `BlogService.delete(userId, id)`
- `BlogService.getDetail(currentUserId, id)`
- `BlogService.recent()`
- `BlogService.listByAuthor(currentUserId, authorId, page, size)`
- `Blog loadOwnedBlog(id, userId)`（私有工具，归属校验）

---

## 6. 已确认事项
1. 全量更新允许改 `title`（仅更新库中展示字段，文件名创建后固定不变）。
2. 浏览量直接以数字记录并公开展示（一期不区分本人/访客，直接 `+1`）。
3. 标签（`t_blog_tag`）通过**独立接口**维护，不随博客创建/更新一起处理（后续补充标签接口）。
4. 首页 `recent` 一期仅做数据库 `LIMIT 10`，热度排序 / ES 检索二期再做。
