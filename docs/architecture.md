# 项目架构

后端是一个 Maven 多模块单体应用。只有 server 需要启动。common 提供 JWT、异常、请求上下文和通用工具，pojo 定义实体、请求与响应对象。server 依赖这两个模块。

```mermaid
flowchart TD
  A[管理端] -->|账号密码 / admin| B[Spring MVC]
  M[微信小程序] -->|微信登录 / user| B
  B --> I[JWT 校验与店铺权限检查]
  I --> S[商品、购物车与订单服务]
  I --> C[AI 会话服务]
  S --> D[(MySQL)]
  S --> R[(Redis)]
  C --> D
  C --> Q[模型客户端]
  Q --> T[后端工具查询当前店铺]
  T --> D
```

## 请求边界

登录接口允许匿名访问。小程序提交临时 code，后端向微信换取 openid 并定位或注册账号。管理端校验员工账号和密码。登录后两端分别携带 authentication 和 token 请求头。店铺相关请求用 X-Shop-Id 指定店铺，后端再验证访问范围。请求结束清理线程上下文。

## 核心流程

- **菜单**按店铺与分类缓存菜品和套餐列表。管理端变更后删除对应店铺缓存。缓存没有固定过期时间，直接改库可能使显示不同步。
- **订单**提交时重新核实在售状态和价格，事务内保存订单、明细并清理购物车。管理端通过 WebSocket 接收提醒。定时任务处理超时订单。
- **AI** 在 ai/AiConversationService 中先保存用户消息，再取最近 10 条成功消息作为上下文。模型调用在事务外执行。AiAssistantService 提供 search_dishes 与 get_shop_info 两个工具，QwenClient 负责 HTTP 通信。成功后写入回复和卡片，失败记录状态。Redis 临时标记限制同用户重叠请求。
- **重试**使用会话 ID、请求 ID 与角色组成唯一键。已完成请求可以重放结果。历史卡片保留当时的内容，加购时重新校验商品。

从 take-out-backend/xiaozhi-server/src/main/java/com/xiaozhi 进入代码。controller 下按用户端和管理端区分，service/impl 实现主要业务，mapper 与 resources/mapper 存放数据库访问逻辑，multishop 负责店铺范围，security 负责登录安全。
