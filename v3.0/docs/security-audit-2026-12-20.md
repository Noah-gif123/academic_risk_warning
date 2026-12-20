# 安全审计与加固记录（2026-12-20）

范围：登录/令牌、接口授权、文件下载、CORS、AI 运行步骤接口、提交包密钥与演示配置。
结论：修复了 4 类高风险问题和 1 类配置问题；仍有演示环境边界和未做的全量渗透/依赖扫描，见文末。

## 已修复

### 1. 令牌明文落库 / 过期不生效 / 单点登录缓存

- 登录令牌从 UUID 原文改为 **SHA-256 哈希**落库，`sys_account.token` 只存 64 位十六进制摘要；浏览器仍拿到原始 token。
- 缓存增加过期时间检查；过期令牌会同时清掉数据库 token、内存缓存和账号-令牌映射。
- 同一账号重新登录时，旧 token 从内存缓存中被立即移除，避免“数据库已失效但缓存仍可用”。
- 修复登录后的 `updateById(account)` 会把刚写入的新 token 哈希覆盖回旧值的问题；现在只更新 `last_login_time`。
- 快照生成前清空所有会话 token，避免把登录态写进演示包；实测旧 token 401、新 token 正常、重复登录旧 token 立即失效。

### 2. AI 运行步骤接口跨角色读取

`GET /api/ai/runs/latest?scene=...` 增加角色白名单：

| 场景 | 允许角色 |
|---|---|
| GROUP_REPORT | TEACHER / COUNSELOR |
| STUDENT_TERM | COUNSELOR |
| REPORT / QA | STUDENT |
| GRADING / QUESTION | TEACHER |

同一 `refId` 可能在不同角色间撞号（学生 1 与辅导员 1），因此只按 `operator_id` 放行不安全；现在同时校验角色。P1 已断言教师不能读辅导员步骤、学生不能读群体报告步骤。

### 3. 文件下载越权与路径穿越

- 学生：只能下载本人有 `enrollment` 记录的教学班文件；
- 辅导员：只能下载名下行政班对应教学班的文件；
- 教师：文件上传人，或同一开课实例（offering）的任课教师；
- 管理员：可下载；
- `ResourceFileService.resolve()` 增加 `normalize()` + `startsWith(root)` 校验，阻断 `../` 路径穿越。

### 4. CORS 任意来源 + 凭证

原配置为 `allowedOriginPatterns("*")` 且 `allowCredentials(true)`。现在只允许：

```text
http://localhost:5173
http://localhost:5174
http://127.0.0.1:5173
http://127.0.0.1:5174
```

可通过 `app.cors.allowed-origins` 配置覆盖。实测 `Origin: http://evil.example` 预检返回 403，`http://localhost:5174` 返回 200 并带 `Access-Control-Allow-Origin`。

### 5. 提交包与演示配置

- 删除 `.tmp-review` 中旧含 Key 的 `academic-risk-warning-v3.0-local-ai-OLD-DO-NOT-SUBMIT.zip`；
- `release` 与 `交付材料` 均不含 `.env` / `ai.env` / 真实 Key；
- `app.auth.captcha-debug` 默认仍为 `false`；演示测试环境才用启动参数打开；
- 快照明文令牌已清空。

## 回归验证

```text
P1 集成验收：PASS=18 FAIL=0
  - 学期报告 12/12 数字对账 + 4 条动作
  - 学期报告 ai_run 5 步
  - 教师/学生越权读取运行步骤被拒
  - 原有 4 端登录、角色隔离、PDF、问卷、通知
分页：辅导员名单 197 人 / 10 页；第 2 页 20 条；只看风险 31 人 / 2 页
文件权限：跨班学生下载返回 code=403；本班学生与教师正常
单点登录：旧 token 401，新 token 200
CORS：evil.example 预检 403，localhost:5174 放行
```

## 仍未做 / 接受的风险

- **Git 历史匿名化**：按用户选择 A 保留历史；当前 HEAD 和提交包已清理，但旧提交仍含历史身份信息与作者邮箱。
- **无速率限制**：登录、验证码、AI 接口没有按 IP/账号限流；演示环境可接受，公网部署前应补。
- **依赖漏洞扫描**：未跑 OWASP dependency-check / npm audit 的完整整改。
- **安全响应头**：未加 CSP、HSTS、X-Frame-Options 等；当前靠反向代理时可补。
- **N+1 与其他列表**：分页只完成辅导员名单；其他列表仍有全量返回/N+1。
- **AI Key 轮换**：旧本地 Key 虽不在提交包，但曾出现在会话中，赛前应轮换。
- **不是渗透测试**：本记录是代码审计与定向回归，不等同于第三方渗透/DAST 结论。
