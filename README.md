# AI-Kit

一个用 Java 17 和 Spring Boot 学习大模型调用的项目。目前包含 YAML 模型配置、聊天请求对象和按模型或提供商 ID 查找客户端的路由。百炼客户端的 HTTP 调用仍待实现。

## 本地运行

- 用 JDK 17 运行 `mvn test`，验证配置绑定和聊天路由。
- 在 IDEA 中运行 `org.puregxl.ragent.Main` 时，在运行配置中设置 `RAG_DEFAULT_DIMENSION`，例如 `1024`。
- 提供商和模型配置在 `src/main/resources/application.yml`。API Key 通过环境变量提供，例如 `BAILIAN_API_KEY`。

部分模型配置和请求类型参考了 [RAgent](https://github.com/nageoffer/ragent)。许可证和来源见 [NOTICE](NOTICE)。
