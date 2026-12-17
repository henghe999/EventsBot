# 线性代数自适应刷题网站

基于 `Vue 3 + Vite + JavaScript`、`Spring Boot + JdbcTemplate/MyBatis Starter`、`MySQL`、`Redis` 的线性代数自适应刷题网站实现。

## 当前完成情况

- 学生端
  - 注册、登录、退出登录
  - 首页概览
  - 账户设置
  - 全站榜 / 班级榜
  - 20 题自适应做题
  - 结果页与历史场次
- 教师端
  - 教师登录后台
  - 题库导入
  - 题目筛选与启停
  - 班级学生管理
  - 学生 rating 详情查看
  - 学生状态切换与密码重置
- 管理员端
  - 教师账号管理
  - 班级管理
  - 系统评分配置管理

## 目录结构

```text
Linear Algebra/
├─ backend/   # Spring Boot 后端
├─ frontend/  # Vue 3 前端
├─ 线性代数自适应刷题网站项目设计文档.docx
└─ build_linear_algebra_doc.py
```

## 环境要求

- JDK 17+
- Node.js 18+
- MySQL 5.5+ / MySQL 8
- Redis 6+

## 数据库与缓存

后端配置文件：

- 首次克隆后，在项目根目录执行 `Copy-Item backend/src/main/resources/application.example.yml backend/src/main/resources/application.yml`，Linux 下使用 `cp`。本机的 `application.yml` 已加入 Git 忽略列表。
- 设置环境变量 `SPRING_DATASOURCE_PASSWORD` 和 `APP_JWT_SECRET`，后者请使用独立生成的至少 64 字节随机密钥。数据库用户名可通过 `SPRING_DATASOURCE_USERNAME` 覆盖。

当前默认连接：

- MySQL: `127.0.0.1:3306/linear_algebra`
- Redis: `127.0.0.1:6379`

首次启动前请确保数据库存在：

```sql
CREATE DATABASE IF NOT EXISTS linear_algebra DEFAULT CHARACTER SET utf8 COLLATE utf8_general_ci;
```

应用启动时会自动执行：

- `schema.sql` 建表
- 默认系统配置初始化
- 默认账号、班级、样例题初始化

## 默认账号

- 首次创建默认账号时，分别设置环境变量 `SEED_ADMIN_PASSWORD`、`SEED_TEACHER_PASSWORD`、`SEED_STUDENT_PASSWORD`，对应 `admin`、`teacher01`、`student01`。已存在账号的密码不会被修改。
- 班级邀请码：`LA2026A`

## 启动方式

### 1. 启动后端

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

后端地址：

- `http://127.0.0.1:8080`

### 2. 启动前端

```powershell
cd frontend
npm install
npm run dev -- --host 127.0.0.1 --port 5173
```

前端地址：

- `http://127.0.0.1:5173`

## 已验证的关键流程

- 学生登录、首页、排行榜、结果页
- 学生完整 20 题答题与 rating 更新
- 教师后台概览、学生管理、rating 详情
- 管理员后台概览、教师列表、配置列表
- 题库 Excel 导入接口
- 前端桌面与移动端基础布局

## 评分与自适应规则

### 单题展示分

- 答错：`0`
- 答对：`75 + 时间分`

时间分规则：

- `t <= 60s`：`25`
- `60s < t <= 240s`：`25 * (240 - t) / 180`
- `t > 240s`：`0`

### 自适应选题

- `theta = (rating - 1000) / 200`
- `p = 1 / (1 + exp(-(theta - difficulty_theta)))`
- 优先命中期望正确率区间 `0.45 ~ 0.75`
- 兜底区间 `0.35 ~ 0.85`

### 内部做题分

- `normalizedScore = rawScore / 100`
- `evidence = normalizedScore - expectedProbability`
- `itemAbilityGain = evidence * difficultyWeight * 100`
- `sessionInternalScore = sum(itemAbilityGain) + rawTotalScore / 20`

### Rating 更新

- `sessionActual = clamp(sessionInternalScore / 100, 0, 1)`
- `sessionExpected = average(expectedProbability)`
- `K = 40 / 28 / 18`（按完成场次分段）
- `ratingDelta = clamp(K * (sessionActual - sessionExpected), -35, 35)`

## Excel 导入表头

至少需要以下列：

- `question_type`
- `chapter_code`
- `stem`
- `answer`
- `difficulty_level`
- `difficulty_theta`

可选列：

- `difficulty_weight`
- `answer_type`
- `tolerance`
- `answer_alt`
- `option_a`
- `option_b`
- `option_c`
- `option_d`

说明：

- `question_type`：`CHOICE` 或 `BLANK`
- `chapter_code`：`DET / MAT / LES / VEC / EIG / QUAD`
- `answer_type`：`EXACT / NUMBER / VECTOR / MATRIX`
- 选择题必须提供 `option_a` 到 `option_d`

## 备注

- 题库、测试报告与本地连接配置不随源码分发。
