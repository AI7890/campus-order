<template>
  <div class="login">
    <div class="login-box">
      <section class="brand-panel">
        <div class="brand-label">小智外卖 / CAMPUS DINING</div>
        <div class="brand-story">
          <span class="brand-kicker">让校园好味道，被更多人发现</span>
          <h1>用心做好每一餐，<br />轻松管理每一天。</h1>
          <p>连接校园商家与学生的智能点餐平台</p>
        </div>
        <div class="brand-footer">
          <span>店铺经营</span><span>订单协作</span><span>AI 辅助选餐</span>
        </div>
      </section>
      <div class="login-form">
        <div class="login-eyebrow">商家与平台工作空间</div>
        <el-form ref="loginForm" :model="loginForm" :rules="loginRules">
          <div class="login-form-title">
            <span style="font-size: 30px; font-weight: 700; color: #292929">小智外卖</span>
          </div>
          <p class="login-subtitle">欢迎回来，请使用您的管理账号登录</p>
          <el-form-item prop="username">
            <el-input
              v-model="loginForm.username"
              type="text"
              auto-complete="off"
              placeholder="账号"
              prefix-icon="iconfont icon-user"
            />
          </el-form-item>
          <el-form-item prop="password">
            <el-input
              v-model="loginForm.password"
              type="password"
              placeholder="密码"
              prefix-icon="iconfont icon-lock"
              @keyup.enter.native="handleLogin"
            />
          </el-form-item>
          <el-form-item style="width: 100%">
            <el-button
              :loading="loading"
              class="login-btn"
              size="medium"
              type="primary"
              style="width: 100%"
              @click.native.prevent="handleLogin"
            >
              <span v-if="!loading">登录</span>
              <span v-else>登录中...</span>
            </el-button>
          </el-form-item>
        </el-form>
      </div>
    </div>
  </div>
</template>

<script lang="ts">
import { Component, Vue, Watch } from 'vue-property-decorator'
import { Route } from 'vue-router'
import { Form as ElForm, Input } from 'element-ui'
import { UserModule } from '@/store/modules/user'
import { isValidUsername } from '@/utils/validate'

@Component({
  name: 'Login',
})
export default class extends Vue {
  private validateUsername = (rule: any, value: string, callback: Function) => {
    if (!value) {
      callback(new Error('请输入用户名'))
    } else {
      callback()
    }
  }
  private validatePassword = (rule: any, value: string, callback: Function) => {
    if (value.length < 6) {
      callback(new Error('密码必须在6位以上'))
    } else {
      callback()
    }
  }
  private loginForm = {
    username: 'admin',
    password: '',
  } as {
    username: String
    password: String
  }

  loginRules = {
    username: [{ validator: this.validateUsername, trigger: 'blur' }],
    password: [{ validator: this.validatePassword, trigger: 'blur' }],
  }
  private loading = false
  private redirect?: string

  @Watch('$route', { immediate: true })
  private onRouteChange(route: Route) {}

  // 登录
  private handleLogin() {
    ;(this.$refs.loginForm as ElForm).validate(async (valid: boolean) => {
      if (valid) {
        this.loading = true
        await UserModule.Login(this.loginForm as any)
          .then((res: any) => {
            if (String(res.code) === '1') {
              this.$router.push(res.data.role === 'DEVELOPER' ? '/shops' : '/dashboard')
            } else {
              // this.$message.error(res.msg)
              this.loading = false
            }
          })
          .catch(() => {
            // this.$message.error('用户名或密码错误！')
            this.loading = false
          })
      } else {
        return false
      }
    })
  }
}
</script>

<style lang="scss">
.login {
  display: flex;
  justify-content: center;
  align-items: center;
  height: 100%;
  // background: #476dbe;
  background-color: #333;
}

.login-box {
  width: 1000px;
  height: 474.38px;
  border-radius: 8px;
  display: flex;
  img {
    width: 60%;
    height: auto;
  }
}

.title {
  margin: 0px auto 10px auto;
  text-align: left;
  color: #707070;
}

.login-form {
  background: #ffffff;
  width: 40%;
  border-radius: 0px 8px 8px 0px;
  display: flex;
  justify-content: center;
  align-items: center;
  .el-form {
    width: 214px;
    height: 307px;
  }
  .el-form-item {
    margin-bottom: 30px;
  }
  .el-form-item.is-error .el-input__inner {
    border: 0 !important;
    border-bottom: 1px solid #fd7065 !important;
    background: #fff !important;
  }
  .input-icon {
    height: 32px;
    width: 18px;
    margin-left: -2px;
  }
  .el-input__inner {
    border: 0;
    border-bottom: 1px solid #e9e9e8;
    border-radius: 0;
    font-size: 12px;
    font-weight: 400;
    color: #333333;
    height: 32px;
    line-height: 32px;
  }
  .el-input__prefix {
    left: 0;
  }
  .el-input--prefix .el-input__inner {
    padding-left: 26px;
  }
  .el-input__inner::placeholder {
    color: #aeb5c4;
  }
  .el-form-item--medium .el-form-item__content {
    line-height: 32px;
  }
  .el-input--medium .el-input__icon {
    line-height: 32px;
  }
}

.login-btn {
  border-radius: 17px;
  padding: 11px 20px !important;
  margin-top: 10px;
  font-weight: 500;
  font-size: 12px;
  border: 0;
  font-weight: 500;
  color: #333333;
  // background: #09a57a;
  background-color: #ffc200;
  &:hover,
  &:focus {
    // background: #09a57a;
    background-color: #ffc200;
    color: #ffffff;
  }
}
.login-form-title {
  height: 36px;
  display: flex;
  justify-content: center;
  align-items: center;
  margin-bottom: 40px;
  .title-label {
    font-weight: 500;
    font-size: 20px;
    color: #333333;
    margin-left: 10px;
  }
}
</style>

<style lang="scss" scoped>
.login {
  background: #edf2e7;
  min-height: 100vh;
  padding: 48px;
  box-sizing: border-box;
}
.login-box {
  width: min(1120px, 100%);
  height: 600px;
  border-radius: 24px;
  overflow: hidden;
  box-shadow: 0 24px 80px rgba(27, 59, 39, 0.14);
}
.brand-panel {
  width: 56%;
  background: #1d4432;
  color: #fff;
  padding: 42px;
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  background-image: radial-gradient(ellipse at 100% 100%, #507140 0, transparent 60%);
}
.brand-label {
  font-size: 16px;
  letter-spacing: 2px;
}
.brand-kicker {
  color: #d9eca9;
  font-size: 15px;
}
.brand-story h1 {
  font-size: 38px;
  line-height: 1.55;
  font-weight: 600;
  margin: 20px 0;
}
.brand-story p {
  color: #cfddc9;
}
.brand-footer {
  display: flex;
  gap: 24px;
  font-size: 13px;
  color: #d9e7ce;
  border-top: 1px solid #5a765b;
  padding-top: 24px;
}
.login-form {
  width: 44%;
  padding: 60px 44px;
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
  justify-content: center;
}
.login-form .el-form {
  width: 100%;
  height: auto;
}
.login-eyebrow {
  font-size: 13px;
  letter-spacing: 2px;
  color: #698060;
  margin-bottom: 22px;
}
.login-subtitle {
  color: #7c8477;
  font-size: 14px;
  margin: 18px 0 32px;
}
.login-form-title {
  height: auto;
}
.login-btn {
  min-height: 46px;
  border-radius: 10px;
}
.login-form ::v-deep .el-input__inner {
  height: 46px;
  background: #f3f6ef;
  border: 1px solid #dce4d5;
  padding-left: 36px;
}
.login-form ::v-deep .el-input__prefix {
  left: 10px;
}
</style>
