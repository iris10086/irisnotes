# 用户模块设计文档

依赖：Spring Boot + MySQL + Redis + JWT + BCrypt + Spring Mail
表：`t_user`（见 `doc/database-design.md` 1.1）

## 1. 设计约定

### 1.1 密码
- 前端**明文**提交密码，安全性由 HTTPS/TLS 保证，应用层不做加密/挑战应答。
- 后端 `BCryptPasswordEncoder` 加密存储，BCrypt 自带随机盐，无独立 salt 列。
- 校验用 `matches(rawPwd, dbHash)`。

### 1.2 鉴权（JWT + Redis SSO）
- 登录成功签发 JWT，payload：`userId`、`username`、`exp`。
- 同时写 Redis `sso:token:{userId} = jwt`，TTL 与 JWT 一致。
- 拦截器校验：验签通过 + Redis 中 token 与请求携带 token **一致**才放行；
  重复登录会覆盖 Redis token，实现「后登录踢前者」的单点。
- 请求头：`Authorization: Bearer <jwt>`。

### 1.3 邮箱验证码
- 6 位数字，存 Redis，TTL 5 分钟。
- 发送频率限制：`email:limit:{email}` 60s 内不可重复发送。
- Redis Key：
  - 注册：`email:code:register:{email}`
  - 注销：`email:code:deregister:{userId}`

### 1.4 统一响应
```json
{ "code": 0, "message": "success", "data": {} }
```
- `code`：0 成功，非 0 业务错误码。
- 分层：`Controller` -> `Service` -> `Mapper`；参数校验用 `@Valid` + JSR-303。

### 1.5 防御性编程要点
- 所有入参非空 / 格式 / 长度校验（`@NotBlank`、`@Email`、`@Size`）。
- 用户名/邮箱存在性校验，唯一约束兜底（捕获 `DuplicateKeyException`）。
- 密码不回传、日志不打印明文；错误提示不区分「用户不存在/密码错误」（统一「账号或密码错误」）防枚举。
- 验证码：一次性（校验后立即删除）、有次数/频率限制。
- 敏感操作（注销）需 JWT + 邮箱验证码双重确认。

---

## 2. 接口设计

基础路径：`/api/user`

| # | 功能 | Method | Path | 鉴权 |
| --- | --- | --- | --- | --- |
| 0 | 发送注册验证码 | POST | `/register/code` | 否 |
| 1 | 用户注册 | POST | `/register` | 否 |
| 2 | 用户登录 | POST | `/login` | 否 |
| 3 | 修改信息 | PUT | `/profile` | 是 |
| 4a | 发送注销验证码 | POST | `/deregister/code` | 是 |
| 4b | 注销账号 | POST | `/deregister` | 是 |
| 5 | 查询用户信息 | GET | `/{userId}` | 是 |

---

### 0. 发送注册验证码 `POST /register/code`

请求：
```json
{ "email": "a@b.com" }
```
流程：
1. 校验邮箱格式。
2. 校验邮箱未被注册（`uk_email`）。
3. 校验 `email:limit:{email}` 是否在冷却中，是则拒绝。
4. 生成 6 位验证码，存 `email:code:register:{email}`（TTL 5min），设置 `email:limit:{email}`（TTL 60s）。
5. 异步发送邮件。

响应：`{ "code": 0, "message": "验证码已发送" }`

错误码：`1001` 邮箱格式错误 / `1002` 邮箱已注册 / `1003` 发送过于频繁。

---

### 1. 用户注册 `POST /register`

请求：
```json
{
  "username": "iris",
  "nickname": "Iris",
  "password": "明文密码",
  "email": "a@b.com",
  "code": "123456"
}
```
校验：
- `username` 非空、长度 4-50、字符集 `[a-zA-Z0-9_]`。
- `nickname` 非空、长度 ≤ 50。
- `password` 非空、长度 6-32。
- `email` 合法邮箱、必填。
- `code` 6 位。

流程：
1. JSR-303 参数校验。
2. 校验 `email:code:register:{email}` 与 `code` 一致，不一致/过期报错。
3. 校验 `username`、`email` 均未被占用。
4. `passwordEncoder.encode(password)` 生成哈希。
5. 组装实体（`status=1`、`create_time`/`update_time`=now、`deleted=0`）入库。
6. 删除验证码 Key。
7. 返回 `userId`。

响应：`{ "code": 0, "data": { "userId": 10001 } }`

错误码：`1002` 邮箱已注册 / `1004` 用户名已存在 / `1005` 验证码错误或过期 / `1006` 参数校验失败。

> 并发兜底：即使先查后插仍可能冲突，靠唯一索引 + 捕获 `DuplicateKeyException` 返回友好提示。

---

### 2. 用户登录 `POST /login`

请求（`account` 可为 username 或 email）：
```json
{ "account": "iris 或 a@b.com", "password": "明文密码" }
```
流程：
1. 判断 `account` 是邮箱还是用户名（是否含 `@`）。
2. 按对应字段查未删除用户；不存在返回统一「账号或密码错误」。
3. 校验 `status=1`（禁用则拒绝）。
4. `passwordEncoder.matches(password, dbHash)`，失败返回统一错误。
5. 签发 JWT，写 Redis `sso:token:{userId}`。
6. 更新 `last_login_time`、`last_login_ip`。
7. 返回 token 与基本信息。

响应：
```json
{ "code": 0, "data": { "token": "xxx.yyy.zzz", "userId": 10001, "nickname": "Iris" } }
```
错误码：`1007` 账号或密码错误 / `1008` 账号已被禁用。

---

### 3. 修改信息 `PUT /profile`（需登录）

从 JWT 取 `userId`，只提交需要变更的字段，后端**动态 SQL**（MyBatis `<set>`）更新非空字段。

请求（字段均可选）：
```json
{ "nickname": "新昵称", "avatar": "url", "password": "新明文密码" }
```
规则：
- `userId` 来自 token，**不接受**前端传入（防越权修改他人）。
- 不允许改 `username`、`email`（如需改邮箱走独立带验证码流程，二期）。
- 传入 `password` 时重新 BCrypt 加密。
- 全部字段为空则返回参数错误。
- 更新 `update_time`；更新后失效 `user:info:{userId}` 缓存。

动态 SQL 示意：
```xml
<update id="updateSelective">
  UPDATE t_user
  <set>
    <if test="nickname != null">nickname = #{nickname},</if>
    <if test="avatar != null">avatar = #{avatar},</if>
    <if test="password != null">password = #{password},</if>
    update_time = #{updateTime}
  </set>
  WHERE id = #{id} AND deleted = 0
</update>
```
响应：`{ "code": 0, "message": "修改成功" }`

错误码：`1006` 参数校验失败 / `1009` 用户不存在。

---

### 4a. 发送注销验证码 `POST /deregister/code`（需登录）

从 JWT 取 `userId` 与用户 `email`：
1. 频率限制校验。
2. 生成验证码存 `email:code:deregister:{userId}`（TTL 5min）。
3. 发送邮件到用户绑定邮箱。

响应：`{ "code": 0, "message": "验证码已发送" }`

### 4b. 注销账号 `POST /deregister`（需登录）

请求：
```json
{ "code": "123456" }
```
流程：
1. 从 JWT 取 `userId`（token 有效性由拦截器保证）。
2. 校验 `email:code:deregister:{userId}` 与 `code` 一致。
3. 逻辑删除：`UPDATE t_user SET deleted = 1, update_time = now WHERE id = ? AND deleted = 0`。
4. 删除 Redis `sso:token:{userId}`（令牌失效）、`user:info:{userId}`、验证码 Key。

响应：`{ "code": 0, "message": "账号已注销" }`

错误码：`1005` 验证码错误或过期 / `1009` 用户不存在。

> 逻辑删除后 `uk_username(username,deleted)` / `uk_email(email,deleted)` 允许同名/同邮箱重新注册。

---

### 5. 查询用户信息 `GET /{userId}`（需登录）

流程：
1. 校验 `userId` 合法。
2. 先查 Redis `user:info:{userId}`，命中直接返回。
3. 未命中查 DB（`deleted=0`），回填缓存（TTL 30min）。
4. 脱敏返回（**不含** password、email 视场景决定是否返回）。

响应：
```json
{
  "code": 0,
  "data": {
    "userId": 10001,
    "username": "iris",
    "nickname": "Iris",
    "avatar": "url",
    "createTime": "2026-01-01T10:00:00"
  }
}
```
错误码：`1009` 用户不存在。

---

## 3. 错误码汇总

| code | 说明 |
| --- | --- |
| 0 | 成功 |
| 1001 | 邮箱格式错误 |
| 1002 | 邮箱已注册 |
| 1003 | 验证码发送过于频繁 |
| 1004 | 用户名已存在 |
| 1005 | 验证码错误或过期 |
| 1006 | 参数校验失败 |
| 1007 | 账号或密码错误 |
| 1008 | 账号已被禁用 |
| 1009 | 用户不存在 |

## 4. 分层与类规划（建议）

```
controller/UserController
service/UserService (+ impl)
service/MailService          # 发送验证码
service/TokenService         # JWT 签发/校验 + Redis SSO
mapper/UserMapper            # 含 updateSelective 动态SQL
entity/User
dto/req/{RegisterReq,LoginReq,UpdateProfileReq,SendCodeReq,DeregisterReq}
dto/resp/{LoginResp,UserInfoResp}
common/Result / ErrorCode / BizException
interceptor/AuthInterceptor  # 校验 Authorization
config/{WebMvcConfig,RedisConfig,MailConfig,SecurityBeanConfig}
util/{JwtUtil,EmailCodeUtil}
```

## 5. 待确认
1. 验证码邮件模板 / 发件邮箱（SMTP 账号）由谁提供？
2. `GET /{userId}` 是否需要登录鉴权（当前设为需要），公开资料页可放开。
3. JWT 有效期设定（建议 access 2h，是否需要 refresh token？一期可不做）。
