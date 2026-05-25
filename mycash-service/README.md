# mycash-service

Spring Boot **3.4.5** 后端（Java 21），持久层 **MyBatis**，包结构按 **业务模块** 划分。版本由仓库根目录 **`../pom.xml`** 父工程统一管理。

## 后端包结构（约定）

| 包路径 | 说明 |
|--------|------|
| `com.mycash.modules.<模块>.controller` | 接口层 |
| `com.mycash.modules.<模块>.service` | 业务层 |
| `com.mycash.modules.<模块>.mapper` | MyBatis Mapper 接口 |
| `com.mycash.modules.<模块>.entity` | 与表对应的实体 |
| `com.mycash.modules.<模块>.dto` | 请求/响应 DTO |
| `com.mycash.config` / `security` / `error` | 全局配置、安全、异常 |

SQL 映射文件：`src/main/resources/mapper/*.xml`。建表：`schema.sql`（随应用 `spring.sql.init` 执行）或手动执行 `src/main/resources/db/init-mysql.sql`。

## 运行

本仓库 **`pom.xml` 使用 `java.version=21`**。若 `mvn` 报错 **「不支持发行版本 21」**，说明 **命令行里的 Java 不是 21**（常见于 `JAVA_HOME` 仍指向 JDK 17）。可先执行：

```powershell
. .\scripts\set-java21.ps1   # 仓库根目录；将 PATH 切到 %USERPROFILE%\.jdks\ms-21.0.8
mvn -version                 # 应显示 Java version 21
```

**默认 `dev` profile**：注册/登录数据写入 **`application-dev.yml` 里配置的本机 MySQL**（需本机 MySQL 已启动且库账号可用）。

```bash
cd mycash-service
mvn spring-boot:run
```

或在仓库根目录：

```bash
mvn -pl mycash-service spring-boot:run
```

切换到最终部署配置时，使用 `prod` profile，并通过环境变量提供数据库与密钥：

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=prod
# 或环境变量：SPRING_PROFILES_ACTIVE=prod
```

启动日志会打印一行 **`MyCash 数据源：profiles=...，JDBC=...`**，请确认 JDBC 为 `jdbc:mysql:...` 时再去库里查 `users` 表。

启动后：

- 探活：<http://localhost:8080/api/v1/ping>
- **Knife4j 文档**：<http://localhost:8080/doc.html>（推荐，中文增强 UI）
- OpenAPI JSON：<http://localhost:8080/v3/api-docs>

### 配置文件

| 文件 | 作用 |
|------|------|
| `application.yml` | **通用**：应用名、端口、默认 `dev` profile、Actuator、AI、OpenAPI/Knife4j 路径、MyBatis |
| `application-dev.yml` | **仅 dev**：本机 MySQL、SQL 初始化、开发日志、开发 JWT、接口文档开关 |
| `application-prod.yml` | **仅 prod**：生产 MySQL 环境变量、关闭 SQL 初始化、生产日志、生产 JWT、关闭接口文档 |
| `src/test/resources/application-test.yml` | **仅 test**：内存 H2 + SQL 初始化 + 测试用 JWT |

默认 **`SPRING_PROFILES_ACTIVE=dev`**。最终部署时设为 `prod`，并提供 `MYSQL_URL`、`MYSQL_USERNAME`、`MYSQL_PASSWORD`、`MYCASH_JWT_SECRET` 等环境变量。

### 认证与用户（简要）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/v1/auth/register` | 注册，返回 `accessToken` / `refreshToken` |
| POST | `/api/v1/auth/login` | 登录 |
| POST | `/api/v1/auth/refresh` | 用 refresh 换新 access |
| GET | `/api/v1/users/me` | 当前用户（Header: `Authorization: Bearer <accessToken>`） |

### 统计与分类（Phase 2，需登录）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/v1/stats/overview` | 时间范围内收入/支出合计与笔数；`from`/`to` 可选（默认近 90 天、至当前） |
| GET | `/api/v1/stats/trend` | 趋势序列；`granularity=DAY\|WEEK\|MONTH\|YEAR`，`direction=EXPENSE\|INCOME` |
| GET | `/api/v1/stats/by-category` | 分类金额占比（依赖流水的 `category_id`；未指定则为「未分类」） |
| GET | `/api/v1/categories` | 系统预置分类列表（用于编辑流水、图例） |

### AI 简报与问答（需 API Key，未配置时相关接口返回 503）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/v1/ai/monthly-report?month=yyyy-MM&mode=FAST\|DEEP` | 月度简报；**默认 FAST**（`deepseek-v4-flash`），`DEEP` 为深度（如 Pro） |
| POST | `/api/v1/ai/chat` | Body: `{ "message", "contextMonth?", "mode"?: "FAST"\|"DEEP" }`，默认 FAST |

响应中含 `analysisMode`、`modelUsed`，以及 **生成时间相关**：`generationStartedAt`（开始处理时间）、`digestBuildDurationMs`（拼摘要毫秒）、`llmDurationMs`（大模型调用毫秒）、`totalDurationMs`（整体毫秒）、`generatedAt`（完成时间）。后端 `com.mycash.modules.ai.service.AiInsightService` 在 **INFO** 打点开始/结束，在 **DEBUG** 打摘要字符数与 LLM prompt 规模。

**密钥**：不要提交到 Git。使用环境变量 `OPENAI_API_KEY`，或将 `application-secrets.local.example.yml` 复制为 **`application-secrets.local.yml`**（已被 `*.local.yml` 忽略）并填写 `spring.ai.openai.api-key`、按需填写 `base-url`（DeepSeek 一般为 `https://api.deepseek.com`）。仅当 `api-key` **非空** 时注册 `ChatModel`（`OpenAiChatOptionalConfig`）；主类已排除语音/向量等非聊天 OpenAI 自动配置。

生产环境请设置环境变量 **`MYCASH_JWT_SECRET`**（或通过配置覆盖 `mycash.jwt.secret`），长度至少 **32 字节**。

### CORS

默认可从 `http://localhost:*` / `http://127.0.0.1:*` 跨域访问，便于 Vue 开发。

## 依赖 / IDEA 报 “not found”（Maven 解析失败）

常见原因：`%USERPROFILE%\.m2\settings.xml` 里存在 **`mirrorOf` 为 `*`** 且指向 **HTTP** 的旧镜像，与 Maven 3.8+ 的 HTTP 拦截冲突。本项目已建议改为：**仅 `mirrorOf=central` + HTTPS**。修改后请在 IDEA 中 **Maven 工具窗 → Reload All Projects**，并确认 **未勾选 Work offline**。

## 使用 MySQL

1. 确保 MySQL 8.0 已启动，账号与 **`application-dev.yml`** 里 `spring.datasource` 一致，或通过环境变量覆盖。  
2. **建库建表**（二选一即可）  
   - **A. 手动执行 SQL**：`mycash-service/src/main/resources/db/init-mysql.sql`（可用命令行、Navicat、IDEA Database 等）。  
   - **B. 只保证能连上 MySQL**：连接串含 `createDatabaseIfNotExist=true` 时可自动建库；`dev` profile 会通过 `schema.sql` 初始化表结构。  
3. 运行：

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

## 测试

在 **`mycash-service`** 目录下：

```bash
mvn test
```

在仓库根目录：

```bash
mvn -pl mycash-service test
```
