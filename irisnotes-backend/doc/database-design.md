# IrisNotes 后端数据库设计（审核稿）

技术栈：Spring Boot + MySQL + Redis + 本地文件存储

> 一期精简：暂不引入 MinIO/S3 与 Elasticsearch。
> - 博客正文 markdown 用**本地文件存储**替代对象存储（`content_path` 存本地相对路径）。
> - 搜索用 **MySQL `LIKE` 模糊查询**替代 ES。
> - 存储与搜索层做接口抽象，二期可平滑替换为 MinIO / ES。

约定：
- 存储引擎 `InnoDB`，字符集 `utf8mb4`，排序规则 `utf8mb4_0900_ai_ci`。
- 主键统一使用 `BIGINT UNSIGNED AUTO_INCREMENT`（后续如需分布式可换雪花 ID）。
- 时间统一使用 `DATETIME`，由应用层写入（避免时区问题）。
- 逻辑删除：`deleted` 字段（0 未删除 / 1 已删除），不做物理删除。
- 所有表带 `create_time` / `update_time` 审计字段。

---

## 1. 用户模块

### 1.1 用户表 `t_user`

| 字段 | 类型 | 允许空 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT UNSIGNED | 否 | AUTO_INCREMENT | 主键 |
| `username` | VARCHAR(50) | 否 | - | 登录名，唯一 |
| `nickname` | VARCHAR(50) | 否 | '' | 昵称/展示名 |
| `password` | VARCHAR(60) | 否 | - | BCrypt 哈希（自带盐，格式 `$2a$...`，定长 60） |
| `avatar` | VARCHAR(255) | 是 | NULL | 头像 URL |
| `email` | VARCHAR(100) | 否 | - | 邮箱（注册必填，唯一，用于验证码/登录） |
| `status` | TINYINT UNSIGNED | 否 | 1 | 状态：0 禁用 / 1 正常 |
| `last_login_time` | DATETIME | 是 | NULL | 最后登录时间 |
| `last_login_ip` | VARCHAR(45) | 是 | NULL | 最后登录 IP（兼容 IPv6） |
| `create_time` | DATETIME | 否 | - | 创建时间 |
| `update_time` | DATETIME | 否 | - | 更新时间 |
| `deleted` | TINYINT UNSIGNED | 否 | 0 | 逻辑删除：0 正常 / 1 已注销 |

索引：
- 主键：`id`
- 唯一索引：`uk_username (username, deleted)`
- 唯一索引：`uk_email (email, deleted)`

```sql
CREATE TABLE `t_user` (
  `id`              BIGINT UNSIGNED  NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username`        VARCHAR(50)      NOT NULL                COMMENT '登录名',
  `nickname`        VARCHAR(50)      NOT NULL DEFAULT ''     COMMENT '昵称',
  `password`        VARCHAR(60)      NOT NULL                COMMENT 'BCrypt哈希(自带盐)',
  `avatar`          VARCHAR(255)     NULL     DEFAULT NULL   COMMENT '头像URL',
  `email`           VARCHAR(100)     NOT NULL                COMMENT '邮箱(注册必填,唯一)',
  `status`          TINYINT UNSIGNED NOT NULL DEFAULT 1      COMMENT '0禁用 1正常',
  `last_login_time` DATETIME         NULL     DEFAULT NULL   COMMENT '最后登录时间',
  `last_login_ip`   VARCHAR(45)      NULL     DEFAULT NULL   COMMENT '最后登录IP',
  `create_time`     DATETIME         NOT NULL                COMMENT '创建时间',
  `update_time`     DATETIME         NOT NULL                COMMENT '更新时间',
  `deleted`         TINYINT UNSIGNED NOT NULL DEFAULT 0      COMMENT '0正常 1已注销',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`, `deleted`),
  UNIQUE KEY `uk_email` (`email`, `deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';
```

> SSO 单点登录相关的 token 不落库，存放在 Redis：
> - `sso:token:{userId}` -> JWT（用于校验单点、踢下线），TTL 与 JWT 过期一致。
> - JWT payload 携带 `userId`、`username`，服务端校验时比对 Redis 中的 token 是否一致。

### 1.2 密码策略

- 传输：登录/注册**明文提交密码**，安全性由 HTTPS/TLS 传输层保证（不在应用层做挑战应答）。
- 存储：后端用 **BCrypt** 加密（`BCryptPasswordEncoder`）。BCrypt 自动生成随机盐并嵌入哈希结果（`$2a$10$...`，定长 60），因此**不需要独立 `salt` 列**。
- 校验：`passwordEncoder.matches(rawPwd, dbHash)`。

详细接口流程见 `doc/user-module-design.md`。

---

## 2. 博客模块

### 2.1 博客表 `t_blog`

正文 markdown 存储在**本地文件系统**（二期可换 S3/MinIO），数据库仅保存元数据与访问路径。

| 字段 | 类型 | 允许空 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT UNSIGNED | 否 | AUTO_INCREMENT | 主键 |
| `title` | VARCHAR(150) | 否 | - | 标题 |
| `summary` | VARCHAR(500) | 是 | NULL | 摘要（列表页展示、ES 索引用） |
| `content_path` | VARCHAR(255) | 否 | - | markdown 文件路径（一期：本地相对路径；二期：S3 对象 key） |
| `cover` | VARCHAR(255) | 是 | NULL | 封面图 URL |
| `author_id` | BIGINT UNSIGNED | 否 | - | 作者 ID（关联 t_user.id） |
| `category_id` | BIGINT UNSIGNED | 是 | NULL | 分类 ID（关联 t_category.id，一篇一分类） |
| `view_count` | BIGINT UNSIGNED | 否 | 0 | 浏览量 |
| `like_count` | BIGINT UNSIGNED | 否 | 0 | 点赞量 |
| `collect_count` | BIGINT UNSIGNED | 否 | 0 | 收藏量 |
| `is_public` | TINYINT UNSIGNED | 否 | 1 | 是否公开：0 私有 / 1 公开 |
| `status` | TINYINT UNSIGNED | 否 | 1 | 状态：0 草稿 / 1 已发布 |
| `create_time` | DATETIME | 否 | - | 创建时间 |
| `update_time` | DATETIME | 否 | - | 最后修改时间 |
| `deleted` | TINYINT UNSIGNED | 否 | 0 | 逻辑删除 |

索引：
- 主键：`id`
- 普通索引：`idx_author (author_id, deleted)` —— 按作者筛选
- 普通索引：`idx_create_time (create_time)` —— 时间排序

```sql
CREATE TABLE `t_blog` (
  `id`            BIGINT UNSIGNED  NOT NULL AUTO_INCREMENT COMMENT '主键',
  `title`         VARCHAR(150)     NOT NULL                COMMENT '标题',
  `summary`       VARCHAR(500)     NULL     DEFAULT NULL   COMMENT '摘要',
  `content_path`  VARCHAR(255)     NOT NULL                COMMENT 'markdown文件路径(一期本地/二期S3)',
  `cover`         VARCHAR(255)     NULL     DEFAULT NULL   COMMENT '封面图URL',
  `author_id`     BIGINT UNSIGNED  NOT NULL                COMMENT '作者ID',
  `category_id`   BIGINT UNSIGNED  NULL     DEFAULT NULL   COMMENT '分类ID',
  `view_count`    BIGINT UNSIGNED  NOT NULL DEFAULT 0      COMMENT '浏览量',
  `like_count`    BIGINT UNSIGNED  NOT NULL DEFAULT 0      COMMENT '点赞量',
  `collect_count` BIGINT UNSIGNED  NOT NULL DEFAULT 0      COMMENT '收藏量',
  `is_public`     TINYINT UNSIGNED NOT NULL DEFAULT 1      COMMENT '0私有 1公开',
  `status`        TINYINT UNSIGNED NOT NULL DEFAULT 1      COMMENT '0草稿 1已发布',
  `create_time`   DATETIME         NOT NULL                COMMENT '创建时间',
  `update_time`   DATETIME         NOT NULL                COMMENT '最后修改时间',
  `deleted`       TINYINT UNSIGNED NOT NULL DEFAULT 0      COMMENT '0正常 1已删除',
  PRIMARY KEY (`id`),
  KEY `idx_author` (`author_id`, `deleted`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='博客表';
```

> 计数字段（view/like/collect）后续可迁移到 Redis 做原子自增，定时回写 MySQL，降低写压力。

### 2.2 分类表 `t_category`

分类为**多级树形结构**（通过 `parent_id` 自关联），一篇博客归属一个分类。初期只填充一级分类（`parent_id = 0`），后续可扩展子级。

| 字段 | 类型 | 允许空 | 默认值 | 说明 |
| --- | --- | --- | --- | --- |
| `id` | BIGINT UNSIGNED | 否 | AUTO_INCREMENT | 主键 |
| `parent_id` | BIGINT UNSIGNED | 否 | 0 | 父分类 ID，0 表示顶级 |
| `name` | VARCHAR(50) | 否 | - | 分类名 |
| `description` | VARCHAR(200) | 是 | NULL | 描述 |
| `level` | TINYINT UNSIGNED | 否 | 1 | 层级：1 顶级，2/3… 子级 |
| `sort` | INT | 否 | 0 | 排序权重 |
| `create_time` | DATETIME | 否 | - | 创建时间 |
| `update_time` | DATETIME | 否 | - | 更新时间 |
| `deleted` | TINYINT UNSIGNED | 否 | 0 | 逻辑删除 |

> 唯一约束改为「同一父级下分类名唯一」`uk_parent_name (parent_id, name, deleted)`。

```sql
CREATE TABLE `t_category` (
  `id`          BIGINT UNSIGNED  NOT NULL AUTO_INCREMENT COMMENT '主键',
  `parent_id`   BIGINT UNSIGNED  NOT NULL DEFAULT 0      COMMENT '父分类ID,0为顶级',
  `name`        VARCHAR(50)      NOT NULL                COMMENT '分类名',
  `description` VARCHAR(200)     NULL     DEFAULT NULL   COMMENT '描述',
  `level`       TINYINT UNSIGNED NOT NULL DEFAULT 1      COMMENT '层级,1顶级',
  `sort`        INT              NOT NULL DEFAULT 0      COMMENT '排序权重',
  `create_time` DATETIME         NOT NULL                COMMENT '创建时间',
  `update_time` DATETIME         NOT NULL                COMMENT '更新时间',
  `deleted`     TINYINT UNSIGNED NOT NULL DEFAULT 0      COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_parent_name` (`parent_id`, `name`, `deleted`),
  KEY `idx_parent` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='分类表';
```

### 2.3 标签表 `t_tag`

一篇博客可有多个标签，多对多，通过 `t_blog_tag` 关联。

```sql
CREATE TABLE `t_tag` (
  `id`          BIGINT UNSIGNED  NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name`        VARCHAR(50)      NOT NULL                COMMENT '标签名',
  `create_time` DATETIME         NOT NULL                COMMENT '创建时间',
  `deleted`     TINYINT UNSIGNED NOT NULL DEFAULT 0      COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_name` (`name`, `deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='标签表';
```

### 2.4 博客-标签关系表 `t_blog_tag`

```sql
CREATE TABLE `t_blog_tag` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `blog_id`     BIGINT UNSIGNED NOT NULL                COMMENT '博客ID',
  `tag_id`      BIGINT UNSIGNED NOT NULL                COMMENT '标签ID',
  `create_time` DATETIME        NOT NULL                COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_blog_tag` (`blog_id`, `tag_id`),
  KEY `idx_tag` (`tag_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='博客标签关系表';
```

### 2.5 点赞关系表 `t_blog_like`

记录「谁点赞了哪篇」；博客表 `like_count` 作为冗余总数用于展示。

```sql
CREATE TABLE `t_blog_like` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `blog_id`     BIGINT UNSIGNED NOT NULL                COMMENT '博客ID',
  `user_id`     BIGINT UNSIGNED NOT NULL                COMMENT '点赞用户ID',
  `create_time` DATETIME        NOT NULL                COMMENT '点赞时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_blog_user` (`blog_id`, `user_id`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='博客点赞关系表';
```

### 2.6 收藏关系表 `t_blog_collect`

```sql
CREATE TABLE `t_blog_collect` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `blog_id`     BIGINT UNSIGNED NOT NULL                COMMENT '博客ID',
  `user_id`     BIGINT UNSIGNED NOT NULL                COMMENT '收藏用户ID',
  `create_time` DATETIME        NOT NULL                COMMENT '收藏时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_blog_user` (`blog_id`, `user_id`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='博客收藏关系表';
```

> 点赞/收藏写入关系表（唯一索引防重复），同时对 `t_blog.like_count` / `collect_count`
> 做 `+1/-1`；高并发下可先用 Redis 计数缓冲再回写。

---

## 3. 缓存与搜索设计说明（非落库）

### 3.1 Redis Key 规划

| Key | 类型 | 说明 | TTL |
| --- | --- | --- | --- |
| `sso:token:{userId}` | String | 单点登录 JWT | 与 JWT 一致 |
| `email:code:register:{email}` | String | 注册邮箱验证码 | 5 min |
| `email:code:deregister:{userId}` | String | 注销邮箱验证码 | 5 min |
| `email:limit:{email}` | String | 验证码发送频率限制 | 60s |
| `user:info:{userId}` | Hash/String | 用户基本信息缓存 | 30 min |
| `blog:view:{blogId}` | String | 浏览量原子自增缓冲 | 定时回写 |
| `blog:like:{blogId}` | String | 点赞量缓冲 | 定时回写 |

### 3.2 搜索方案

**一期（当前）**：使用 MySQL `LIKE` 模糊查询。
- 检索范围：`t_blog.title`、`t_blog.summary`。
- 示例：`WHERE deleted = 0 AND is_public = 1 AND (title LIKE CONCAT('%', ?, '%') OR summary LIKE CONCAT('%', ?, '%'))`。
- 作者/分类/标签筛选走各自索引与关系表。
- 局限：`LIKE '%kw%'` 无法命中正文、且不走索引；数据量大后再升级。

**二期（规划）**：接入 Elasticsearch 索引 `blog_index`，支持正文全文检索。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | keyword | 博客 ID |
| `title` | text (ik 分词) | 标题 |
| `summary` | text (ik 分词) | 摘要 |
| `content` | text (ik 分词) | 正文 |
| `authorId` | keyword | 作者 ID |
| `authorName` | keyword | 作者昵称 |
| `categoryId` | keyword | 分类 ID |
| `tags` | keyword[] | 标签列表 |
| `isPublic` | boolean | 是否公开 |
| `createTime` | date | 创建时间 |

数据同步：MySQL 写入后通过 应用双写 / Canal 监听 binlog 同步到 ES（二期确定方案）。

---

## 4. 表清单汇总

| 表名 | 说明 |
| --- | --- |
| `t_user` | 用户表 |
| `t_blog` | 博客表（含分类外键、点赞/收藏冗余计数） |
| `t_category` | 分类表（一篇一分类） |
| `t_tag` | 标签表 |
| `t_blog_tag` | 博客-标签多对多关系 |
| `t_blog_like` | 点赞关系表 |
| `t_blog_collect` | 收藏关系表 |

## 5. 已确认事项

1. 分类为多级树形结构（`parent_id` 自关联），初期只填充一级（`parent_id=0`）。
2. 登录/注册明文提交密码（依赖 HTTPS），后端用 BCrypt 加密存储（自带盐，无独立 salt 列）。
3. 浏览量暂不做防刷。
4. 评论模块暂不做。
5. 一期不引入 MinIO/S3 与 ES：正文用本地文件存储，搜索用 MySQL 模糊查询；存储/搜索做接口抽象便于二期替换。

> 设计已定稿，可进入建表脚本 / 实体类落地阶段。
