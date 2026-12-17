# 线性代数自适应刷题网站高强度测试资产

本目录把高强度测试计划落成可执行资产，目标是在独立测试库中验证功能落实、手机端体验和 100-300 并发课程级压力。

## 目录

- `data/generate-dataset.mjs`：生成 600 个学生和约 2000 题的 SQL 数据。
- `tools/generate-excel-fixture.ps1`：生成教师导入压测使用的 `.xlsx` 文件。
- `k6/high-intensity.js`：API 压测主脚本，支持登录首页、完整刷题、排行榜热点、教师后台、冲击恢复场景。
- `playwright/mobile-core.spec.js`：手机端核心 E2E。
- `playwright/playwright.config.js`：Playwright 配置。
- `sql/verify-after-run.sql`：压测后数据库一致性核验 SQL。
- `reports/report-template.md`：压测报告模板。

## 环境约定

- 后端：`http://localhost:8080`
- 前端：`http://localhost:5173`
- 测试库：`linear_algebra_test`
- Redis：使用独立 database，例如 `1`
- 使用测试库初始化时设置的 `SEED_ADMIN_PASSWORD`、`SEED_TEACHER_PASSWORD`、`SEED_STUDENT_PASSWORD`。生成的压测学生沿用 `student01` 的密码。

## 推荐执行顺序

1. 创建独立测试库，并让后端指向 `linear_algebra_test` 与 Redis database `1`。
2. 启动后端一次，让 `schema.sql` 和初始化账号执行完成。
3. 生成并导入压测数据：

```powershell
node tests/high-intensity/data/generate-dataset.mjs --students 600 --questions 2000 > tests/high-intensity/data/generated-high-intensity.sql
# 在本机提前配置测试库 MYSQL_PWD
$mysql = "mysql" # 或 C:\Program Files\MySQL\MySQL Server 5.5\bin\mysql.exe
Get-Content -Raw tests/high-intensity/data/generated-high-intensity.sql | & $mysql --host=127.0.0.1 --port=3306 --user=root linear_algebra_test --default-character-set=utf8
```

4. 安装前端 E2E 依赖并运行手机端测试：

```powershell
cd frontend
npm install
npm run test:e2e:mobile
```

Playwright 配置在 Windows 默认使用本机 Edge，因此通常不需要下载 Chromium。若实验室服务器要改用 Playwright 自带 Chromium，先执行：

```powershell
cd frontend
npm run test:e2e:install
$env:E2E_BROWSER_CHANNEL='bundled'
npm run test:e2e:mobile
```

5. 运行后端业务规则回归：

```powershell
cd backend
.\mvnw.cmd test
$env:RUN_HIGH_INTENSITY_TESTS='true'
.\mvnw.cmd -Dtest=HighIntensityApiContractTests test
```

6. 运行 k6 压测：

```powershell
k6 run tests/high-intensity/k6/high-intensity.js -e SCENARIO=auth-home
k6 run tests/high-intensity/k6/high-intensity.js -e SCENARIO=full-quiz
k6 run tests/high-intensity/k6/high-intensity.js -e SCENARIO=leaderboard-hot
k6 run tests/high-intensity/k6/high-intensity.js -e SCENARIO=teacher-backoffice
k6 run tests/high-intensity/k6/high-intensity.js -e SCENARIO=spike-recovery
```

7. 压测后执行数据库核验：

```powershell
# 在本机提前配置测试库 MYSQL_PWD
$mysql = "mysql" # 或 C:\Program Files\MySQL\MySQL Server 5.5\bin\mysql.exe
Get-Content -Raw tests/high-intensity/sql/verify-after-run.sql | & $mysql --host=127.0.0.1 --port=3306 --user=root linear_algebra_test --default-character-set=utf8
```

## 通过标准

- 300 并发持续 10 分钟无服务崩溃。
- 总错误率 `< 1%`。
- 学生首页与排行榜 P95 `<= 1s`。
- 答题提交 P95 `<= 2s`。
- 完整 20 题场次完成率 `>= 99%`。
- 数据库核验无重复题号、无重复答题记录、每个结算场次只有 1 条 rating 历史。
