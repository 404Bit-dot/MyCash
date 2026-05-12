# MyCash

个人财务管理项目。

## 仓库结构

| 目录 | 说明 |
|------|------|
| `pom.xml` | Maven 父工程（统一版本与模块） |
| `mycash-service/` | Spring Boot API（原 `mycash-server`） |
| `mycash-web/` | Vue 3 + Vite 前端 |

在仓库根目录可执行 **`mvn -pl mycash-service spring-boot:run`** 或进入 `mycash-service` 再运行 Maven。

详细规划见根目录 `AI财务管理平台-项目规划.md`。
