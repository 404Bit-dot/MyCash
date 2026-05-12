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

**默认 `mysql` profile**：注册/登录数据写入 **`application-mysql.yml` 里配置的 MySQL**（需本机 MySQL 已启动且库账号可用）。

```bash
cd mycash-service
mvn spring-boot:run
```

或在仓库根目录：

```bash
mvn -pl mycash-service spring-boot:run
```

仅快速试接口、**不连 MySQL** 时，使用内存 H2（**重启数据清空**）：

```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--spring.profiles.active=local
# 或环境变量：SPRING_PROFILES_ACTIVE=local
```

启动日志会打印一行 **`MyCash 数据源：profiles=...，JDBC=...`**，请确认 JDBC 为 `jdbc:mysql:...` 时再去库里查 `users` 表。

启动后：

- 探活：<http://localhost:8080/api/v1/ping>
- **Knife4j 文档**：<http://localhost:8080/doc.html>（推荐，中文增强 UI）
- OpenAPI JSON：<http://localhost:8080/v3/api-docs>

### 配置文件

| 文件 | 作用 |
|------|------|
| `application.yml` | **通用**：应用名、端口、默认 profile、Actuator、日志、JWT、OpenAPI/Knife4j |
| `application-mysql.yml` | **仅 mysql**：数据源 + JPA（与通用配置叠加） |
| `src/test/resources/application-test.yml` | **仅 test**：内存 H2 + `create-drop` + 测试用 JWT |

默认 **`SPRING_PROFILES_ACTIVE=mysql`**。不连库试跑时设 `local`（不写 `spring.datasource` → 自动内存 H2）。

### 认证与用户（简要）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/v1/auth/register` | 注册，返回 `accessToken` / `refreshToken` |
| POST | `/api/v1/auth/login` | 登录 |
| POST | `/api/v1/auth/refresh` | 用 refresh 换新 access |
| GET | `/api/v1/users/me` | 当前用户（Header: `Authorization: Bearer <accessToken>`） |

生产环境请设置环境变量 **`MYCASH_JWT_SECRET`**（或通过配置覆盖 `mycash.jwt.secret`），长度至少 **32 字节**。

### CORS

默认可从 `http://localhost:*` / `http://127.0.0.1:*` 跨域访问，便于 Vue 开发。

## 依赖 / IDEA 报 “not found”（Maven 解析失败）

常见原因：`%USERPROFILE%\.m2\settings.xml` 里存在 **`mirrorOf` 为 `*`** 且指向 **HTTP** 的旧镜像，与 Maven 3.8+ 的 HTTP 拦截冲突。本项目已建议改为：**仅 `mirrorOf=central` + HTTPS**。修改后请在 IDEA 中 **Maven 工具窗 → Reload All Projects**，并确认 **未勾选 Work offline**。

## 使用 MySQL

1. 确保 MySQL 8.0 已启动，账号与 **`application-mysql.yml`** 里 `spring.datasource` 一致。  
2. **建库建表**（二选一即可）  
   - **A. 手动执行 SQL**：`mycash-service/src/main/resources/db/init-mysql.sql`（可用命令行、Navicat、IDEA Database 等）。  
   - **B. 只保证能连上 MySQL**：连接串含 `createDatabaseIfNotExist=true` 时可自动建库；`ddl-auto: update` 会在**首次启动应用**时自动建/更新 `users` 表。  
3. 运行：

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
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
