"""生成仅用于空库的初始化 SQL。密码由本人在终端交互输入。"""
import base64
import getpass
import hashlib
import secrets

password = getpass.getpass("设置 admin 密码（12 至 64 个字符）: ")
if not 12 <= len(password) <= 64 or password != getpass.getpass("再次输入: "):
    raise SystemExit("长度不符合要求或两次输入不同")
salt = secrets.token_bytes(16)
digest = hashlib.pbkdf2_hmac("sha256", password.encode(), salt, 600000, 32)
encoded = "pbkdf2$600000$" + "$".join(base64.b64encode(v).decode() for v in (salt, digest))
print("SET NAMES utf8mb4;")
print("INSERT INTO employee(name,username,password,phone,sex,id_number,status,role,shop_id,create_time,update_time) "
      f"VALUES('平台管理员','admin','{encoded}','','1','',1,'DEVELOPER',NULL,NOW(),NOW());")
