# 本地安装与复现

以下命令在项目根目录用 macOS 或 Linux 终端执行。准备 JDK 21、Maven 3.9、MySQL 8、Redis、Node.js 22 或 24、npm、Python 3 和 OpenSSL。微信端还需要微信开发者工具。开发时先启动 MySQL 和 Redis，默认端口分别是 3306 和 6379，Redis 使用 DB1。

## 1. 初始化独立空库

仅用于新建的演示库。如果同名库已存在，请换一个库名并同步修改开发配置。不要把整套脚本重复导入原业务库。

```bash
mysql -u root -p -e "CREATE DATABASE xiaozhi_take_out CHARACTER SET utf8mb4"
mysql -u root -p xiaozhi_take_out < database/schema.sql
umask 077
python3 database/create_admin.py > admin-init.sql
mysql -u root -p xiaozhi_take_out < admin-init.sql
rm admin-init.sql
```

管理员用户名为 admin，密码由你自行输入。脚本只生成带随机盐的 PBKDF2 哈希。初始没有店铺、商品或顾客记录。表结构已经包含 AI 会话表。

## 2. 配置和启动后端

```bash
cd take-out-backend
cp xiaozhi-server/src/main/resources/application-dev.example.yml xiaozhi-server/src/main/resources/application-dev.yml
export JWT_ADMIN_SECRET="$(openssl rand -hex 32)"
export JWT_USER_SECRET="$(openssl rand -hex 32)"
export MYSQL_PASSWORD='替换为本地数据库密码'
export EMPLOYEE_INITIAL_PASSWORD='替换为自己生成的员工初始密码'
mvn clean package
java -jar xiaozhi-server/target/xiaozhi-server-1.0-SNAPSHOT.jar
```

本地配置默认使用 root，实际连接账号和库名可在复制后的文件中改。Redis 设有密码时配置 SPRING_REDIS_PASSWORD。员工初始密码至少 12 位，仅传统新增员工入口使用。请在本地运行配置中保存环境变量，避免把凭据写入仓库或终端历史。重新生成 JWT 密钥后旧登录令牌会失效。IDEA 可导入后端父 pom，设置相同变量后运行 XiaozhiApplication。确认日志显示 dev 且监听 8080。

## 3. 启动管理端

新开终端，在根目录执行以下命令。

```bash
cd admin
npm ci --legacy-peer-deps
npm run serve
```

打开 http://localhost:8888 ，用 admin 和初始化密码登录。创建店铺和商户账号，设置营业状态，添加并启用分类与菜品。页面请求通过 /api 代理到本机后端的 /admin。若登录提示网络错误，先确认后端端口和 Redis 可用。发布构建使用 NODE_OPTIONS=--openssl-legacy-provider npm run build。

## 4. 编译微信小程序

先在后端设置 WECHAT_APP_ID 和 WECHAT_APP_SECRET 并重启。另开终端，在根目录执行以下命令。小程序只需要 AppID，不要填写 AppSecret。

```bash
cd take-out-miniapp
npm ci --legacy-peer-deps
export WECHAT_APP_ID='替换为自己的小程序AppID'
export VUE_APP_API_BASE_URL='http://localhost:8080'
npm run build:mp-weixin
```

微信开发者工具导入 take-out-miniapp/unpackage/dist/build/mp-weixin，确认有 app.json。开发者工具本地调试可临时关闭合法域名检查。真机将 localhost 换为手机可访问的电脑局域网地址，重新构建。正式环境使用配置好的 HTTPS 域名与 build:mp-weixin:release。没有微信配置时只能编译，无法完成微信登录。

## 5. 选配服务与验收

| 功能 | 后端配置 |
| --- | --- |
| 对话 | QWEN_BASE_URL 填兼容服务的基础地址，不含末尾的 /chat/completions。DASHSCOPE_API_KEY 提供运行时密钥，QWEN_MODEL 指定支持工具调用的模型 |
| 步行距离 | AMAP_WEB_KEY 和店铺实际经纬度。演示坐标请勿用于配送 |
| 图片 | 开发默认 local。使用 OSS 时将 upload-storage 改为 oss，设置 OSS_ENDPOINT、OSS_BUCKET、OSS_ACCESS_KEY_ID、OSS_ACCESS_KEY_SECRET |

先验证管理端能保存商品，再检查小程序能看到相同店铺和商品。加购后查看购物车，添加地址后提交测试订单。启用对话后询问菜单，关闭页面再打开检查历史。若 AI 不可用，请检查模型配置、服务连通性和店铺营业状态。开发环境仅模拟支付。
