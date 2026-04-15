# 数据库表设计

[建表脚本](../database/schema.sql) 是空库初始化入口，包含字段类型、默认值、主键和索引。选择 MySQL 8，连接字符集使用 utf8mb4。部分旧业务表使用 utf8mb3，存储表情前需验证兼容性。

| 表 | 职责与关联 |
| --- | --- |
| shop | 店铺资料、营业状态、坐标及删除标识 |
| employee | 账号、密码哈希、角色与 shop_id，平台管理员可不绑定店铺 |
| user | 小程序用户，以 openid 匹配微信身份 |
| address_book | user_id 对应用户的收货地址 |
| shop_banner | 首页广告和目标店铺 |
| shop_display_order | 店铺展示顺序 |
| category | 店内分类，type 区分菜品和套餐 |
| dish | 菜品所属店铺、分类、价格和起售状态 |
| dish_flavor | dish_id 对应菜品的口味选项 |
| setmeal | 套餐分类、售价、图片与状态 |
| setmeal_dish | 套餐与菜品的多对多关系，copies 表示份数 |
| shopping_cart | 用户在店内选择的菜品或套餐、口味与数量 |
| orders | 订单号、用户、店铺、金额、订单及支付状态 |
| order_detail | order_id 对应订单的商品快照 |
| ai_chat_session | 用户在店铺中的会话，按 sequence_id 分页 |
| ai_chat_message | 会话内的文本、回复快照、请求编号和处理状态 |

## 主要逻辑关系

```mermaid
erDiagram
  SHOP ||--o{ CATEGORY : owns
  CATEGORY ||--o{ DISH : groups
  CATEGORY ||--o{ SETMEAL : groups
  DISH ||--o{ DISH_FLAVOR : offers
  SETMEAL ||--o{ SETMEAL_DISH : includes
  DISH ||--o{ SETMEAL_DISH : joins
  USER ||--o{ ADDRESS_BOOK : owns
  USER ||--o{ SHOPPING_CART : adds
  USER ||--o{ ORDERS : places
  SHOP ||--o{ ORDERS : receives
  ORDERS ||--o{ ORDER_DETAIL : contains
  USER ||--o{ AI_CHAT_SESSION : starts
  SHOP ||--o{ AI_CHAT_SESSION : scopes
  AI_CHAT_SESSION ||--o{ AI_CHAT_MESSAGE : contains
```

图中表示业务关系，部分关联由应用校验。多店共用业务表，店铺数据以 shop_id 区分。购物车和订单还需检查 user_id。聊天消息通过 session_id 归属会话，删除会话会级联删除消息。消息唯一键为 (session_id, request_id, role)，同一请求可以同时有一条用户消息和一条助手回复。
