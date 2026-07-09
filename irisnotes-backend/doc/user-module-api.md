# 用户模块接口文档（前端调试用）

> 后端实现见 `controller/UserController`、`doc/user-module-design.md`。

## 通用约定

- **Base URL**：`http://localhost:8080`
- **基础路径**：`/api/user`
- **请求体格式**：`application/json`（除路径参数外均为 JSON body）
- **鉴权方式**：需登录接口在请求头携带 `Authorization: Bearer <jwt>`。
  - token 由登录接口返回；后登录会踢掉前一次登录（单点）。
  - 未携带 / 无效 / 被踢下线：返回 HTTP `401`，body 为 `{"code":1401,"message":"未登录或登录已失效","data":null}`。
- **统一响应结构**：

```json
{ "code": 0, "message": "success", "data": {} }
```

| 字段 | 说明 |
| --- | --- |
| `code` | 0 成功；非 0 业务错误码（见文末错误码表） |
| `message` | 提示信息 |
| `data` | 业务数据，可能为 `null` |

- **参数校验失败**统一返回 `code=1006`（`message` 为 `参数校验失败`）。

---

## 接口一览

| # | 功能 | Method | Path | 鉴权 |
| --- | --- | --- | --- | --- |
| 0 | 发送注册验证码 | POST | `/api/user/register/code` | 否 |
| 1 | 用户注册 | POST | `/api/user/register` | 否 |
| 2 | 用户登录 | POST | `/api/user/login` | 否 |
| 3 | 修改信息 | PUT | `/api/user/profile` | 是 |
| 4a | 发送注销验证码 | POST | `/api/user/deregister/code` | 是 |
| 4b | 注销账号 | POST | `/api/user/deregister` | 是 |
| 5 | 查询用户信息 | GET | `/api/user/{userId}` | 是 |

---

## 0. 发送注册验证码

`POST /api/user/register/code` — 无需鉴权

**请求体**

| 字段 | 类型 | 必填 | 校验 |
| --- | --- | --- | --- |
| `email` | string | 是 | 合法邮箱，≤100 字符 |

```json
{ "email": "a@b.com" }
```

**成功响应**

```json
{ "code": 0, "message": "success", "data": null }
```

**错误码**：`1001` 邮箱格式错误 / `1002` 邮箱已注册 / `1003` 验证码发送过于频繁（60s 冷却）。

> 验证码为 6 位数字，有效期 5 分钟。

---

## 1. 用户注册

`POST /api/user/register` — 无需鉴权

**请求体**

| 字段 | 类型 | 必填 | 校验 |
| --- | --- | --- | --- |
| `username` | string | 是 | 长度 4-50，仅 `a-zA-Z0-9_` |
| `nickname` | string | 是 | 长度 ≤50 |
| `password` | string | 是 | 明文，长度 6-32 |
| `email` | string | 是 | 合法邮箱，≤100 字符 |
| `code` | string | 是 | 6 位数字验证码 |

```json
{
  "username": "iris",
  "nickname": "Iris",
  "password": "secret1",
  "email": "a@b.com",
  "code": "123456"
}
```

**成功响应**

```json
{ "code": 0, "message": "success", "data": { "userId": 10001 } }
```

**错误码**：`1002` 邮箱已注册 / `1004` 用户名已存在 / `1005` 验证码错误或过期 / `1006` 参数校验失败。

---

## 2. 用户登录

`POST /api/user/login` — 无需鉴权

**请求体**

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| `account` | string | 是 | 用户名或邮箱（含 `@` 视为邮箱） |
| `password` | string | 是 | 明文密码 |

```json
{ "account": "iris", "password": "secret1" }
```

**成功响应**

```json
{
  "code": 0,
  "message": "success",
  "data": { "token": "xxx.yyy.zzz", "userId": 10001, "nickname": "Iris" }
}
```

**错误码**：`1007` 账号或密码错误（不区分用户不存在/密码错误）/ `1008` 账号已被禁用。

> 后续需鉴权接口，请在请求头带 `Authorization: Bearer <token>`。

---

## 3. 修改信息

`PUT /api/user/profile` — **需鉴权**

`userId` 取自 token，不接受前端传入。字段均可选，仅更新非空字段；三者全空返回参数错误。不支持修改 `username`、`email`。

**请求体**

| 字段 | 类型 | 必填 | 校验 |
| --- | --- | --- | --- |
| `nickname` | string | 否 | 长度 ≤50 |
| `avatar` | string | 否 | URL，≤255 字符 |
| `password` | string | 否 | 明文新密码，长度 6-32 |

```json
{ "nickname": "新昵称", "avatar": "https://.../a.png", "password": "newpass1" }
```

**成功响应**

```json
{ "code": 0, "message": "success", "data": null }
```

**错误码**：`1006` 参数校验失败（含全部为空）/ `1009` 用户不存在 / `1401` 未登录。

---

## 4a. 发送注销验证码

`POST /api/user/deregister/code` — **需鉴权**

无请求体。从 token 取 `userId`，验证码发送到该用户绑定邮箱。

**成功响应**

```json
{ "code": 0, "message": "success", "data": null }
```

**错误码**：`1003` 验证码发送过于频繁 / `1009` 用户不存在 / `1401` 未登录。

---

## 4b. 注销账号

`POST /api/user/deregister` — **需鉴权**

**请求体**

| 字段 | 类型 | 必填 | 校验 |
| --- | --- | --- | --- |
| `code` | string | 是 | 6 位数字验证码 |

```json
{ "code": "123456" }
```

**成功响应**

```json
{ "code": 0, "message": "success", "data": null }
```

注销为逻辑删除，同时使当前 token 失效（需重新注册/登录）。

**错误码**：`1005` 验证码错误或过期 / `1009` 用户不存在 / `1401` 未登录。

---

## 5. 查询用户信息

`GET /api/user/{userId}` — **需鉴权**

**路径参数**

| 参数 | 类型 | 说明 |
| --- | --- | --- |
| `userId` | long | 正整数 |

**成功响应**（脱敏，不含 password/email）

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "userId": 10001,
    "username": "iris",
    "nickname": "Iris",
    "avatar": "https://.../a.png",
    "createTime": "2026-01-01T10:00:00"
  }
}
```

**错误码**：`1009` 用户不存在 / `1401` 未登录。

---

## 错误码汇总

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
| 1401 | 未登录或登录已失效 |
| 1500 | 系统异常 |

---

## curl 调试示例

```bash
# 1) 发送注册验证码
curl -X POST http://localhost:8080/api/user/register/code \
  -H "Content-Type: application/json" \
  -d '{"email":"a@b.com"}'

# 2) 注册
curl -X POST http://localhost:8080/api/user/register \
  -H "Content-Type: application/json" \
  -d '{"username":"iris","nickname":"Iris","password":"secret1","email":"a@b.com","code":"123456"}'

# 3) 登录（拿 token）
curl -X POST http://localhost:8080/api/user/login \
  -H "Content-Type: application/json" \
  -d '{"account":"iris","password":"secret1"}'

# 4) 查询用户信息（带 token）
curl http://localhost:8080/api/user/10001 \
  -H "Authorization: Bearer <token>"

# 5) 修改信息
curl -X PUT http://localhost:8080/api/user/profile \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <token>" \
  -d '{"nickname":"新昵称"}'
```
