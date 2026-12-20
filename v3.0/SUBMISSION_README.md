# 学情预警与个性化学习管理系统 · v3.0 比赛提交包

本包是传智杯 AI 创新应用挑战赛的源码提交包。

## 固定演示数据

包内使用完整演示快照（`sql/snapshot_v3.sql`），当前学期 `2026-2027-1`：

```text
1 个当前学期
8 个行政班
308 名学生
9 门课程
50 个教学班
14 名教师
1,927 条选课
662 条预警
530 条干预
19 份学习评价报告
792 条通知
```

另含 `2024-2025-1`、`2024-2025-2`、`2025-2026-2` 三个历史合成学期：每学期 6 门课程 / 18 个教学班 / 308 名学生 / 1,848 条选课；风险状态分别为 264/366/264 红、1,584/1,482/1,584 绿，预警 264/366/264 条；无干预与报告。由内置合成生成器生成基础数据（学生 308 / 课程 6 / 每课 3 个教学班 / 16 周 / 8 次考勤），再按每 7/5/7 人注入缺课样本并重跑风险引擎；用于验证学期切换和风险概览，不是真实试点。

账号：

```text
学生   20250001
教师   1001
辅导员 C001
教务   admin001
```

## 目录

```text
backend/             Spring Boot 4 后端源码
frontend/            Vue 3 + Vite 前端源码
sql/                 建库、增量脚本与 v3 演示快照
docs/                OpenAPI、Prompt 演进、Prompt 快照、消融表、启动说明
eval/                Agent / RAG 评测用例与结果
evidence/            P0–P3 证据卡与消融原始数据
p3/                  Diagnostician Prompt、Dify 配置与 parity 材料
ai/                  RAG / Dify 说明（不含模型密钥）
docker-compose.yml   一键应用栈
.env.v3.example      环境变量模板
source-manifest.txt  生成时的 Git 提交信息
README.md            本文件
```

## 一键启动

前置：Docker Desktop。

```bash
copy .env.v3.example .env
# 可选：在 .env 里填 AI_LLM_KEY；不填则报告自动降级为规则模板

docker compose up -d --build
```

访问：

```text
前端 http://localhost:5174
后端 http://localhost:18101
```

停止：

```bash
docker compose down
```

> 首次构建需要拉取 MySQL / Gradle / Node 镜像，时间较长。

## 10 分钟复现顺序

```text
0–2 分钟：安装/确认 Docker Desktop
2–4 分钟：复制 .env.v3.example 为 .env
4–7 分钟：docker compose up -d --build
7–9 分钟：等待 MySQL/app/web healthy
9–10 分钟：打开 5174，四端登录，查看固定演示数据
```

检查命令：

```bash
docker compose ps
curl http://127.0.0.1:18101/api/ai/health
```

`verify_p1.mjs` 在源码仓库根目录运行，需 `.env` 中 `CAPTCHA_DEBUG=true`；验收后改回 false。

## 本机启动

前置：JDK 17、Node 18+、MySQL 8。

```bash
# 1. 导入 SQL
#    sql/ 下按 README 顺序执行，或直接导入 sql/snapshot_v3.sql

# 2. 后端
cd backend
./gradlew bootRun

# 3. 前端
cd ../frontend
npm install
npm run dev -- --port 5174
```

后端默认端口以 `backend/src/main/resources/application.yml` 为准；提交包 Docker 固定使用 `18101`。

## 演示账号

口令均为 `000000`。

| 角色 | 登录号 |
|---|---|
| 学生 | `20250001` |
| 教师 | `1001` |
| 辅导员 | `C001` |
| 教务 | `admin001` |

## 验证

```text
GET http://127.0.0.1:18101/api/ai/health
GET http://localhost:5174/index.html
```

AI Key 未配置时：

```text
enabled=true / directReady=false
报告自动使用规则模板，页面仍可用
```

配置真实 Key 后：

```text
source=LLM
model / promptVersion / tokens 会写入报告
```

## 过程证据

| 目录 | 内容 |
|---|---|
| `eval/` | Agent 30 题、RAG 回放、P3 parity、基线 |
| `evidence/` | P0–P3 证据卡、消融原始 JSON |
| `p3/` | Diagnostician Prompt、Dify 工具契约、parity 截图 |
| `docs/ai-collaboration/` | 国赛三组核心 AI 迭代逐轮档案（Prompt / AI 第一版 / 人工抓错 / 修复 / 验证） |
| `docs/security-audit-2026-12-20.md` | 安全审计与加固记录（令牌哈希/单点登录、角色隔离、文件授权、CORS） |
| `docs/judge-brief-2026-12-20.pdf` | 国赛评委一页速览 |
| `docs/intervention-effectiveness-2026-12-20.md` | 干预有效性观察性证据与边界 |
| `docs/experiments/ai-credibility-eval-2026-12-20.md` | 30 班三臂 AI 可信度实验与边界 |
| `docs/prompt-history.md` | Prompt 版本与变更记录 |
| `docs/ablation.md` | 因子消融与阈值敏感性表 |

## 已知边界

- 部分 Agent 保留确定性基线，真实 AI 主链路为报告写作与部分解释/答疑；
- 问卷与通知为方案 B（发布 / 列表 / 已读），不含完整答卷分析；
- 演示数据为拟真种子数据，不是真实学校试点；
- 自动化测试以单元测试 + P1 验收脚本为主，未做全页面 E2E 和并发压测；
- 生产部署还需 HTTPS、密钥管理、备份、监控和分场景限流。

## 安全

- `ai.env` 和真实 API Key 不进入提交包；
- 演示数据中的姓名、学号、手机号均为虚构；
- 课程资料仅用于教学演示。
