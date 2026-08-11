# AI Point Vision 项目架构与设计说明

> 品牌：**AI源点 / AI Point Vision**  
> 定位：AI 能力实验室｜图像识别、文件 OCR、智能问数、文生文等一站式 AI Demo 集合  
> 作者：zhangjun  
> Maven 工程名：`difyagent`｜访问路径：`http://host:8080/difyagent/`

---

## 一、项目概览

**AI Point Vision** 是一个轻量的 **AI 能力聚合网关（BFF）**。本服务不训练模型，职责是：

1. 提供统一的静态前端门户与各 Demo 页面  
2. 将浏览器请求转发到多个 **Dify** / **RAGFlow** 应用  
3. 完成文件上传中转、流式/阻塞响应透传  

核心定位：**Spring Boot 后端 + 静态前端 + Dify 多应用编排**。

当前版本 **不依赖数据库、不接入 CAS**，用户标识在 Demo 接口中使用固定默认值。

### 系统截图

门户首页（`index.html`）展示统一品牌栏与五个已对接后端的 AI Demo 入口：

![AI Point Vision 门户首页](docs/images/system-home.png)

*图：AI源点 / AI Point Vision — 功能门户（智能文件识别、智能录入、智能图片识别、智能问数、智能文生文）*

---

## 二、技术栈

| 层级 | 技术 |
|------|------|
| 后端 | Spring Boot 2.6.13、Java 8 |
| 打包 | WAR（可部署外部 Tomcat，也可内嵌启动） |
| HTTP 客户端 | OkHttp 4.x |
| JSON | org.json、Fastjson、Jackson |
| 前端 | 原生 HTML + jQuery + Bootstrap |
| AI 平台 | Dify（多 App Key）、RAGFlow 风格 Chat API |
| 品牌资源 | `static/css/brand.css` + `static/js/brand.js` |

**说明：** 已移除 `spring-boot-starter-jdbc`、Oracle 驱动与 CAS 相关依赖；启动类排除 `DataSourceAutoConfiguration`，避免无数据源时报错。

---

## 三、整体架构

```mermaid
flowchart TB
    subgraph Client["浏览器"]
        Index[index.html 功能门户]
        SmartPages[smart-*.html 各场景页]
        Brand[品牌栏 brand.js]
    end

    subgraph Gateway["difyagent (Spring Boot WAR)"]
        Controllers[AIController]
        AiService[AiService]
        HttpClient[HttpClient]
        Cors[CorsConfig]
    end

    subgraph External["外部 AI 平台"]
        Dify1[Dify - 文件识别/录入]
        Dify2[Dify - 智能问数]
        Dify3[Dify - 图片/招聘文生文]
        RAGFlow[RAGFlow Chat API]
    end

    Brand --> Index
    Brand --> SmartPages
    Index --> SmartPages
    SmartPages --> Controllers
    Controllers --> AiService
    AiService --> HttpClient
    HttpClient --> Dify1 & Dify2 & Dify3 & RAGFlow
```

**分层职责：**

| 层级 | 职责 |
|------|------|
| 前端 | 场景入口、表单交互、结果展示；品牌栏统一注入 |
| Controller | 接收 HTTP、组装请求体、返回 JSON / SSE |
| Service | 调用外部 AI API、解析响应、流式转发 |
| HttpClient | 封装 BASE_URL、API_KEY、Chat ID、OkHttp 调用 |

---

## 四、后端设计

### （一）启动与部署

`EasyDeepSeekApplication` 继承 `SpringBootServletInitializer`：

- 支持打包为 WAR 部署到外部 Tomcat  
- 支持 `main()` 本地独立运行  
- 排除数据源自动配置：

```java
@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class})
```

### （二）Controller 层

统一前缀 `/ai`，由 `AIController` 提供全部业务接口：

| 端点 | 功能 | 响应模式 | 前端页面 |
|------|------|----------|----------|
| `POST /ai/upload` | 文件上传到 Dify | JSON | 识别 / 录入 / 图片 |
| `POST /ai/process` | 智能文件识别校验 | JSON | `smart-valid.html` |
| `POST /ai/processautoinput` | 合同智能录入 | JSON | `smart-entry.html` |
| `POST /ai/image-recognition` | 图片识别 | JSON | `smart-image.html` |
| `POST /ai/bi-query` | 智能问数 | SSE 流 | `smart-bi.html` |
| `POST /ai/generate-jd` | 生成职位描述 | JSON | `smart-recruitment.html` |
| `POST /ai/generate-interview-questions` | 生成面试题 | JSON | `smart-recruitment.html` |
| `POST /ai/msg` | 简单 Chat（RAGFlow） | 同步 | 预留 |
| `POST /ai/submit` | 流式 Chat（SSE） | SSE | 预留 |

Demo 接口统一使用默认用户标识 `DEFAULT_USER_ID`（如 `1006827`），供 Dify `user` 字段透传。

### （三）Service 层 — `AiService`

`AiService` 为业务中枢，主要能力：

1. **Dify `chat-messages`**：文件识别、自动录入、图片识别、招聘文生文（各场景独立 Bearer Token）  
2. **RAGFlow Chat API**：创建会话、流式补全（`createSessionWithChatAssistant` / `createChatCompletion1`）  
3. **文件上传**：`POST /v1/files/upload`，返回 `fileId` 供后续识别  
4. **流式透传**：智能问数将 Dify SSE 逐行写回浏览器  

### （四）外部 API 封装 — `HttpClient`

集中管理 RAGFlow 侧配置：

| 常量 | 含义 |
|------|------|
| `BASE_URL` | Chat API 基础地址 |
| `API_KEY` | 通用助手密钥 |
| `CHAT_ID` / `DOCUMENT_ID` | 通用 Chat / 文档 ID |
| `CHAT_ID_JZWJ` / `DOCUMENT_ID_JZWJ` | 建筑五金专用 ID |

设计要点：

- 支持按 `isHardware` 切换通用 / 建筑五金助手  
- HTTPS 客户端信任内网自签证书（仅适配内网场景）  
- Dify 原生 API 与 RAGFlow 封装 API 并存  

### （五）配置与跨域

`application.properties` 主要配置：

| 配置项 | 说明 |
|--------|------|
| `server.port=8080` | 服务端口 |
| `server.servlet.context-path=/difyagent` | 上下文路径 |
| `spring.autoconfigure.exclude=...DataSourceAutoConfiguration` | 禁用数据源自动配置 |
| Tomcat / MVC 长超时 | 适配 AI 慢响应与长连接 |

`CorsConfig` 开放跨域，便于本地前端联调。

---

## 五、前端设计

### （一）品牌栏（全站统一）

各 HTML 页面统一引入：

- `./css/brand.css`：品牌样式  
- `./js/brand.js`：在页顶注入「AI源点 / AI Point Vision」与实验室简介，页底注明作者 zhangjun  

### （二）门户页 `index.html`

卡片式入口，仅保留已对接本后端 API 的五个 Demo：

| 功能 | 页面 | 后端接口 |
|------|------|----------|
| 智能文件识别 | `smart-valid.html` | `/ai/upload`、`/ai/process` |
| 智能录入 | `smart-entry.html` | `/ai/upload`、`/ai/processautoinput` |
| 智能图片识别 | `smart-image.html` | `/ai/upload`、`/ai/image-recognition` |
| 智能问数 | `smart-bi.html` | `/ai/bi-query` |
| 智能文生文 | `smart-recruitment.html` | `/ai/generate-jd`、`/ai/generate-interview-questions` |

### （三）子页面交互模式

**阻塞型（文件识别为例）：**

```
选文件 → POST /difyagent/ai/upload → 取得 fileId
     → POST /difyagent/ai/process（fileIds + query）
     → 后端转 Dify blocking
     → 返回 { success, result } 展示
```

**流式（智能问数）：**

```
输入问题 → POST /difyagent/ai/bi-query
        → AiService 透传 Dify streaming
        → 前端按 data: 事件实时渲染
```

前端无 SPA：每场景独立 HTML；公共逻辑放在 `app.js`、`entry.js`。

---

## 六、Dify 多应用编排

采用 **「一个网关 + 多个 Dify App」** 模式：后端负责 HTTP 代理与场景路由，Dify 负责 Prompt / 工作流 / 模型调用。

| 场景 | 调用方式 | 响应模式 |
|------|----------|----------|
| 文件识别 | 内网 Dify `chat-messages` | blocking |
| 智能录入 | 同上，独立 App Key | blocking |
| 图片识别 | 同上，独立 App Key | blocking |
| 招聘 JD / 面试题 | 同上，独立 App Key | blocking |
| 智能问数 | Dify 问数应用 | streaming |
| RAG 问答（预留） | RAGFlow Chat API | streaming |

扩展新场景建议路径：**新增 Controller 方法 → AiService 调用新 App Key → 新增 HTML 页 → 门户加入口**。

---

## 七、典型数据流

### （一）智能问数（流式）

```
用户输入问题
  → POST /ai/bi-query
  → AiService.processQueryWithDifyStreaming()
  → Dify streaming API
  → PrintWriter 写 "data: {...}\n\n"
  → 前端实时渲染
```

### （二）RAG 流式问答（预留，链路不完整）

```
POST /ai/submit
  → 创建 RAGFlow session
  → 从 userEmitters 取 SseEmitter
  → createChatCompletion1() 读流并推送
```

说明：`userEmitters` 有定义与使用，但缺少建立 SSE 连接的注册端点，该链路目前对门户 Demo 不可达。

---

## 八、目录结构

```
ai-point-vision/
├── pom.xml                              # Maven，WAR 打包
├── ARCHITECTURE.md                      # 本文档
├── src/main/java/com/cese2/deepseek/
│   ├── EasyDeepSeekApplication.java     # 启动类（排除 DataSource 自动配置）
│   ├── controller/
│   │   └── AIController.java            # 全部 /ai/* 接口
│   ├── service/
│   │   └── AiService.java               # Dify / RAGFlow 调用与流式转发
│   ├── config/
│   │   └── CorsConfig.java              # 跨域
│   └── util/
│       └── HttpClient.java              # 外部 API 与 OkHttp 封装
├── src/main/resources/
│   ├── application.properties           # 端口、context-path、排除 JDBC
│   └── static/
│       ├── index.html                   # 功能门户
│       ├── smart-valid.html             # 文件识别
│       ├── smart-entry.html             # 智能录入
│       ├── smart-image.html             # 图片识别
│       ├── smart-bi.html                # 智能问数
│       ├── smart-recruitment.html       # 文生文（招聘）
│       ├── css/brand.css                # 品牌样式
│       ├── js/brand.js                  # 品牌栏注入
│       ├── js/app.js                    # 文件识别逻辑
│       └── js/entry.js                  # 智能录入逻辑
└── web/WEB-INF/web.xml                  # 空 web.xml（Servlet 4.0）
```

---

## 九、设计特点与改进建议

### （一）现有特点

- 场景清晰，Controller / Service 职责分离，扩展成本低  
- 多 Dify App 通过独立 Key 隔离，互不影响  
- WAR + 长超时，适合内网 Tomcat 与 AI 慢响应  
- 全站统一品牌栏，门户只展示已对接后端的 Demo  

### （二）改进建议

1. **密钥外置**：App Key、BASE_URL 硬编码在源码中，建议迁到配置中心或环境变量  
2. **协议统一**：Dify 原生与 RAGFlow Chat API 混用，可逐步收敛调用封装  
3. **补齐 SSE 注册端点**：若要启用 `/ai/submit` 流式问答，需提供建立 `SseEmitter` 的 GET/连接接口  
4. **统一异常与文档**：建议增加全局异常处理和 OpenAPI / Swagger  
5. **用户标识**：当前固定 `DEFAULT_USER_ID`，若后续多用户，可再引入轻量登录（不必回到完整 CAS）  

---

## 十、总结

AI Point Vision（AI源点）是一个 **薄后端网关 + 重 AI 平台（Dify）** 的企业 AI Demo 平台。

- **后端**：HTTP 代理、文件中转、流式透传，不落库、不连 CAS  
- **AI 能力**：文档理解、图片识别、问数、招聘文生文等均在各 Dify 应用中配置  
- **前端**：轻量静态页 + 统一品牌，门户聚合五个已落地场景  

本文档随代码演进维护；重大结构变更时请同步更新本节与目录结构。
