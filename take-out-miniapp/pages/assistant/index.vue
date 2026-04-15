<template>
  <view class="assistant-page">
    <scroll-view
      class="conversation"
      scroll-y
      :scroll-into-view="scrollTarget"
      scroll-with-animation
    >
      <view class="intro">
        <view class="eyebrow">小智 · AI 点餐助手</view>
        <view class="headline">今天想吃点什么？</view>
        <view class="subtitle">告诉我预算和口味，一起从店内菜单挑选。</view>
        <view class="suggestions">
          <view v-for="prompt in prompts" :key="prompt" class="chip" @tap="send(prompt)">{{
            prompt
          }}</view>
        </view>
      </view>
      <button v-if="hasOlder" class="history-more" :disabled="loading || sending" @tap="loadOlder">
        加载更早消息
      </button>
      <view v-if="loading" class="thinking">正在读取聊天记录…</view>
      <view v-for="(message, index) in messages" :key="index" class="message" :class="message.role">
        <view class="speaker">{{ message.role === 'user' ? '我' : '点餐助手' }}</view>
        <view class="bubble"
          ><text selectable>{{ message.content }}</text></view
        >
        <view v-if="message.choices && message.choices.length" class="clarification">
          <view class="clarification-hint">点击选择，也可以在下方直接输入</view>
          <view class="clarification-options">
            <button
              v-for="(choice, choiceIndex) in message.choices"
              :key="choiceIndex"
              class="clarification-choice"
              :disabled="sending || loading || index !== messages.length - 1"
              :data-message-index="index"
              :data-choice-index="choiceIndex"
              @tap="chooseAnswer"
            >
              {{ choice }}
            </button>
          </view>
        </view>
        <view v-for="(dish, dishIndex) in message.dishes" :key="dish.id" class="dish-card">
          <view class="dish-main">
            <image v-if="dish.image" class="dish-image" :src="dish.image" mode="aspectFill" />
            <view class="dish-info">
              <view class="dish-name">{{ dish.name }}</view>
              <view class="dish-description">{{ dish.description || '店内在售菜品' }}</view>
              <view class="price">¥{{ money(dish.price) }}<text class="unit"> / 份</text></view>
            </view>
          </view>
          <button
            class="choose"
            :disabled="adding"
            :data-message-index="index"
            :data-dish-index="dishIndex"
            @tap="chooseFromCard"
          >
            选口味 · 加入购物车
          </button>
        </view>
      </view>
      <view v-if="sending" class="thinking">正在等待 AI 回复，最多约 55 秒…</view>
      <view v-if="error" class="error"
        ><text>{{ error }}</text
        ><button size="mini" @tap="retry">重试</button></view
      >
      <view class="notice"
        >AI 建议仅供选餐参考，价格以菜品卡片和结算页为准。过敏原信息请联系商家确认。</view
      >
      <view id="conversation-end" class="end" />
    </scroll-view>
    <view class="composer">
      <view class="toolbar"
        ><text @tap="backToMenu">返回菜单 / 查看购物车</text><text @tap="openHistory">历史</text
        ><text @tap="reset">新对话</text></view
      >
      <view class="input-row">
        <input
          v-model="draft"
          class="input"
          :disabled="sending || loading || !ready"
          maxlength="1000"
          confirm-type="send"
          placeholder="例如：30 元以内，想吃鸡肉"
          @confirm="send()"
        />
        <button
          class="send"
          :disabled="sending || loading || !ready || !draft.trim()"
          @tap="send()"
        >
          {{ sending ? '思考中' : '发送' }}
        </button>
      </view>
    </view>
    <view v-if="historyOpen" class="overlay" @tap="historyOpen = false">
      <view class="sheet" @tap.stop>
        <view class="sheet-title">当前店铺的对话<text @tap="historyOpen = false">关闭</text></view>
        <view class="subtitle">记录保存在账号中，换设备登录也可以查看。</view>
        <scroll-view scroll-y class="session-list">
          <view v-if="!sessions.length" class="notice">还没有历史对话</view>
          <view v-for="session in sessions" :key="session.id" class="session-row">
            <button
              class="session-title"
              :disabled="loading"
              :data-session-id="session.id"
              @tap="openSession"
            >
              {{ session.title }}
            </button>
            <button
              class="session-delete"
              :disabled="loading"
              :data-session-id="session.id"
              @tap="deleteSession"
            >
              删除
            </button>
          </view>
          <button v-if="moreSessions" :disabled="loading" @tap="loadMoreSessions">
            加载更多对话
          </button>
        </scroll-view>
      </view>
    </view>
    <view v-if="selected" class="overlay" @tap="closeSelection">
      <view class="sheet" @tap.stop>
        <view class="sheet-title"
          >{{ selected.name }} <text class="price">¥{{ money(selected.price) }}</text></view
        >
        <scroll-view scroll-y class="flavor-list">
          <view v-for="flavor in selected.flavors || []" :key="flavor.id" class="flavor">
            <view class="flavor-title">{{ flavor.name }}</view>
            <view class="options">
              <view
                v-for="option in options(flavor.value)"
                :key="option"
                class="option"
                :class="{ active: selections[flavor.id] === option }"
                @tap="selectFlavor(flavor.id, option)"
                >{{ option }}</view
              >
            </view>
          </view>
          <view v-if="!selected.flavors || !selected.flavors.length" class="subtitle"
            >标准口味，加入 1 份</view
          >
        </scroll-view>
        <view class="sheet-actions"
          ><button :disabled="adding" @tap="closeSelection">取消</button
          ><button class="confirm" :disabled="adding || !canAdd" @tap="add">
            {{ adding ? '加入中…' : '确认加入 1 份' }}
          </button></view
        >
      </view>
    </view>
  </view>
</template>
<script>
import { request } from '../../utils/request'
export default {
  data() {
    return {
      draft: '',
      messages: [],
      sending: false,
      adding: false,
      error: '',
      failedText: '',
      scrollTarget: '',
      selected: null,
      selections: {},
      historyKey: '',
      sessionId: '',
      sessionConfirmed: false,
      pending: null,
      ready: false,
      loading: false,
      hasOlder: false,
      historyOpen: false,
      sessions: [],
      moreSessions: false,
      prompts: ['30 元以内，想吃鸡肉', '一个人吃，推荐两道菜', '有哪些清淡的菜？'],
    }
  },
  async onShow() {
    try {
      const result = await request({ url: '/user/shop/status' })
      if (result.data !== 1) {
        uni.showToast({
          title: '店铺已打烊，暂不能使用 AI 选餐',
          icon: 'none',
        })
        uni.switchTab({ url: '/pages/shops/index' })
      }
    } catch (e) {
      this.error = e.msg || '无法确认营业状态，请稍后重试'
      uni.switchTab({ url: '/pages/shops/index' })
    }
  },
  async onLoad() {
    const id = this.$store.state.userId
    if (!id) return
    this.historyKey =
      'xiaozhi-assistant-draft-v3:' + id + ':' + (this.$store.state.selectedShop || {}).id
    try {
      const saved = uni.getStorageSync(this.historyKey)
      if (saved) {
        this.draft = typeof saved.draft === 'string' ? saved.draft : ''
        this.sessionId = typeof saved.sessionId === 'string' ? saved.sessionId : ''
        this.pending = saved.pending || null
        this.sessionConfirmed = !!saved.sessionConfirmed
      }
    } catch (_) {}
    await this.initialize()
  },
  onHide() {
    this.saveHistory()
  },
  onUnload() {
    this.saveHistory()
  },
  computed: {
    canAdd() {
      return (
        this.selected &&
        this.selected.id != null &&
        (this.selected.flavors || []).every(f => this.selections[f.id] !== undefined)
      )
    },
  },
  methods: {
    saveHistory() {
      if (!this.historyKey) return
      try {
        uni.setStorageSync(this.historyKey, {
          draft: this.draft,
          sessionId: this.sessionId,
          sessionConfirmed: this.sessionConfirmed,
          pending: this.pending,
        })
      } catch (_) {
        uni.showToast({
          title: '聊天记录未能保存，本地空间可能不足',
          icon: 'none',
        })
      }
    },
    newId() {
      return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, c => {
        const n = Math.floor(Math.random() * 16)
        return (c === 'x' ? n : (n & 3) | 8).toString(16)
      })
    },
    async initialize() {
      if (this.loading) return
      this.loading = true
      this.error = ''
      try {
        const result = await request({ url: '/user/ai/sessions' })
        this.sessions = result.data.sessions || []
        this.moreSessions = result.data.hasMore
        if (!this.sessionId) this.sessionId = this.sessions.length ? this.sessions[0].id : ''
        if (this.sessionId && this.pending && !this.sessionConfirmed) {
          await request({
            url: '/user/ai/sessions',
            method: 'POST',
            params: { sessionId: this.sessionId },
          })
        }
        if (this.sessionId) {
          try {
            await this.fetchMessages()
          } catch (e) {
            if (e.msg !== '对话不存在或无权访问') throw e
            this.sessionId = this.sessions.length ? this.sessions[0].id : ''
            this.pending = null
            this.sessionConfirmed = false
            if (this.sessionId) await this.fetchMessages()
          }
        }
        this.ready = true
        this.saveHistory()
      } catch (e) {
        this.error = e.msg || '读取聊天记录失败，请重试'
      } finally {
        this.loading = false
      }
    },
    async fetchMessages(before) {
      const result = await request({
        url: '/user/ai/sessions/' + this.sessionId + '/messages',
        params: before ? { before } : {},
      })
      this.sessionConfirmed = true
      const rows = result.data.messages || []
      this.hasOlder = !!result.data.hasMore
      this.messages = before ? rows.concat(this.messages) : rows
      if (!before) {
        const last = this.messages[this.messages.length - 1]
        this.failedText = ''
        if (last && last.role === 'user') {
          this.pending = { requestId: last.requestId, content: last.content }
          this.failedText = last.content
          this.error =
            last.status === 'processing'
              ? '上次消息仍在处理中，可稍后重试读取结果'
              : '上次请求未完成，可以重试'
        } else if (this.pending) {
          const done = this.messages.some(
            m => m.role === 'assistant' && m.requestId === this.pending.requestId,
          )
          if (done) this.pending = null
          else {
            this.failedText = this.pending.content
            this.error = '上次发送未确认，可以重试'
          }
        }
        this.bottom()
      }
    },
    async loadOlder() {
      if (this.loading || this.sending || !this.hasOlder || !this.messages.length) return
      this.loading = true
      try {
        await this.fetchMessages(this.messages[0].id)
      } catch (e) {
        uni.showToast({ title: e.msg || '加载失败', icon: 'none' })
      } finally {
        this.loading = false
      }
    },
    async openHistory() {
      if (this.sending || this.loading) return
      this.loading = true
      try {
        const result = await request({ url: '/user/ai/sessions' })
        this.sessions = result.data.sessions || []
        this.moreSessions = !!result.data.hasMore
        this.historyOpen = true
      } catch (e) {
        uni.showToast({ title: e.msg || '加载失败', icon: 'none' })
      } finally {
        this.loading = false
      }
    },
    async loadMoreSessions() {
      if (this.loading || !this.moreSessions) return
      this.loading = true
      try {
        const result = await request({
          url: '/user/ai/sessions',
          params: { before: this.sessions[this.sessions.length - 1].cursor },
        })
        this.sessions = this.sessions.concat(result.data.sessions || [])
        this.moreSessions = !!result.data.hasMore
      } catch (e) {
        uni.showToast({ title: e.msg || '加载失败', icon: 'none' })
      } finally {
        this.loading = false
      }
    },
    async openSession(event) {
      if (this.loading || this.sending) return
      const id = event.currentTarget.dataset.sessionId
      this.loading = true
      const old = {
        id: this.sessionId,
        pending: this.pending,
        error: this.error,
      }
      this.sessionId = id
      try {
        this.pending = null
        this.error = ''
        await this.fetchMessages()
        this.ready = true
        this.historyOpen = false
        this.saveHistory()
      } catch (e) {
        this.sessionId = old.id
        this.pending = old.pending
        this.error = old.error
        uni.showToast({ title: e.msg || '加载失败', icon: 'none' })
      } finally {
        this.loading = false
      }
    },
    deleteSession(event) {
      const id = event.currentTarget.dataset.sessionId
      uni.showModal({
        title: '删除对话',
        content: '将删除服务器中的这段聊天记录，无法恢复。',
        success: async res => {
          if (!res.confirm || this.loading || this.sending) return
          this.loading = true
          try {
            await request({ url: '/user/ai/sessions/' + id, method: 'DELETE' })
            this.sessions = this.sessions.filter(s => s.id !== id)
            if (this.sessionId === id) {
              this.sessionId = ''
              this.sessionConfirmed = false
              this.messages = []
              this.pending = null
              this.failedText = ''
              this.error = ''
              this.hasOlder = false
              this.ready = true
              this.saveHistory()
            }
          } catch (e) {
            uni.showToast({ title: e.msg || '删除失败', icon: 'none' })
          } finally {
            this.loading = false
          }
        },
      })
    },
    money(value) {
      return Number(value).toFixed(2)
    },
    options(value) {
      try {
        const list = JSON.parse(value)
        return Array.isArray(list) ? list.filter(v => typeof v === 'string') : []
      } catch (_) {
        return []
      }
    },
    bottom() {
      this.scrollTarget = ''
      this.$nextTick(() => {
        this.scrollTarget = 'conversation-end'
      })
    },
    async send(text, retryId) {
      const content = typeof text === 'string' ? text : this.draft.trim()
      if (this.sending || this.loading || !this.ready || !content) return
      if (!this.$store.state.token) {
        uni.showToast({ title: '请先返回首页登录', icon: 'none' })
        return
      }
      this.error = ''
      this.failedText = ''
      this.draft = ''
      this.sending = true
      const requestId = retryId || this.newId()
      this.pending = { requestId, content }
      let userMessage = this.messages.find(m => m.role === 'user' && m.requestId === requestId)
      if (!userMessage) {
        userMessage = { role: 'user', content, requestId, failed: false }
        this.messages.push(userMessage)
      }
      userMessage.failed = false
      this.saveHistory()
      this.bottom()
      try {
        if (!this.sessionId) this.sessionId = this.newId()
        this.saveHistory()
        if (!this.sessionConfirmed) {
          await request({
            url: '/user/ai/sessions',
            method: 'POST',
            params: { sessionId: this.sessionId },
          })
          this.sessionConfirmed = true
          this.saveHistory()
        }
        const result = await request({
          url: '/user/ai/chat',
          method: 'POST',
          params: { message: content, sessionId: this.sessionId, requestId },
          timeout: 55000,
        })
        this.messages.push({
          role: 'assistant',
          requestId,
          content: result.data.reply,
          dishes: result.data.dishes || [],
          choices: Array.isArray(result.data.choices)
            ? result.data.choices.filter(choice => typeof choice === 'string').slice(0, 4)
            : [],
        })
        this.pending = null
      } catch (err) {
        userMessage.failed = true
        this.failedText = content
        this.error = err.msg || '请求失败，请稍后重试'
      } finally {
        this.sending = false
        this.saveHistory()
        this.bottom()
      }
    },
    chooseAnswer(event) {
      const data = event.currentTarget.dataset
      const index = Number(data.messageIndex)
      if (this.sending || index !== this.messages.length - 1) return
      const message = this.messages[index]
      const choice = message && (message.choices || [])[Number(data.choiceIndex)]
      if (typeof choice === 'string') this.send(choice)
    },
    async retry() {
      if (this.sending || this.loading) return
      if (!this.ready) return this.initialize()
      if (this.pending) return this.send(this.pending.content, this.pending.requestId)
    },
    async reset() {
      if (this.sending || this.adding || this.loading) return
      this.loading = true
      const id = this.newId()
      try {
        await request({
          url: '/user/ai/sessions',
          method: 'POST',
          params: { sessionId: id },
        })
        this.sessionId = id
        this.sessionConfirmed = true
        this.messages = []
        this.error = ''
        this.failedText = ''
        this.pending = null
        this.draft = ''
        this.hasOlder = false
        this.ready = true
        this.saveHistory()
      } catch (e) {
        uni.showToast({ title: e.msg || '创建失败', icon: 'none' })
      } finally {
        this.loading = false
      }
    },
    chooseFromCard(event) {
      // 使用明确的索引，避免小程序编译器把嵌套循环表达式当作对象属性路径。
      const data = event.currentTarget.dataset
      const message = this.messages[Number(data.messageIndex)]
      this.choose(message && (message.dishes || [])[Number(data.dishIndex)])
    },
    choose(dish) {
      this.selected = null
      this.selections = {}
      if (!dish || dish.id == null || !dish.name || !Number.isFinite(Number(dish.price))) {
        uni.showToast({
          title: '菜品信息不完整，请重新获取推荐',
          icon: 'none',
        })
        return
      }
      this.selected = dish
    },
    selectFlavor(id, value) {
      this.$set(this.selections, id, value)
    },
    closeSelection() {
      if (!this.adding) this.selected = null
    },
    async add() {
      if (this.adding || !this.canAdd) return
      this.adding = true
      try {
        await request({
          url: '/user/ai/cart',
          method: 'POST',
          params: { dishId: this.selected.id, flavors: this.selections },
        })
        this.selected = null
        uni.showToast({ title: '已加入购物车', icon: 'success' })
      } catch (err) {
        uni.showToast({
          title: err.msg || '加购失败，请检查购物车后重试',
          icon: 'none',
          duration: 3000,
        })
      } finally {
        this.adding = false
      }
    },
    backToMenu() {
      uni.navigateBack({
        fail: () => uni.reLaunch({ url: '/pages/index/index' }),
      })
    },
  },
}
</script>
<style scoped>
.assistant-page {
  height: 100vh;
  display: flex;
  flex-direction: column;
  background: #f7f6f2;
  color: #252a26;
}
.conversation {
  flex: 1;
  height: 0;
  box-sizing: border-box;
  padding: 0 30rpx;
}
.intro {
  padding: 46rpx 0 28rpx;
}
.eyebrow {
  color: #67806b;
  font-size: 23rpx;
  letter-spacing: 3rpx;
}
.headline {
  font-size: 48rpx;
  font-weight: 700;
  margin: 18rpx 0;
}
.subtitle {
  color: #7c827d;
  font-size: 26rpx;
  line-height: 1.7;
}
.suggestions {
  display: flex;
  flex-wrap: wrap;
  gap: 14rpx;
  margin-top: 28rpx;
}
.chip {
  background: #fff;
  border: 1rpx solid #dfe5da;
  border-radius: 40rpx;
  padding: 15rpx 23rpx;
  font-size: 24rpx;
}
.message {
  margin: 24rpx 0;
}
.speaker {
  font-size: 22rpx;
  color: #8a9088;
  margin-bottom: 10rpx;
}
.bubble {
  padding: 24rpx;
  background: #fff;
  border-radius: 0 24rpx 24rpx;
  font-size: 29rpx;
  line-height: 1.75;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
.user {
  margin-left: 55rpx;
}
.user .speaker {
  text-align: right;
}
.user .bubble {
  background: #e2ecd7;
  border-radius: 24rpx 0 24rpx 24rpx;
}
.history-more {
  margin: 16rpx auto;
  font-size: 24rpx;
  color: #244b38;
  background: #e5edda;
}
.session-list {
  max-height: 65vh;
  margin-top: 24rpx;
}
.session-row {
  display: flex;
  align-items: center;
  border-bottom: 1rpx solid #dfe5da;
  padding: 12rpx 0;
}
.session-title {
  flex: 1;
  min-width: 0;
  text-align: left;
  font-size: 28rpx;
  background: transparent;
  color: #244b38;
}
.session-delete {
  font-size: 24rpx;
  color: #a24f2f;
  background: transparent;
}
.clarification {
  margin-top: 18rpx;
}
.clarification-hint {
  color: #55684b;
  font-size: 23rpx;
  margin-bottom: 12rpx;
}
.clarification-options {
  display: flex;
  flex-wrap: wrap;
  gap: 14rpx;
}
.clarification-choice {
  margin: 0;
  padding: 14rpx 24rpx;
  min-height: 80rpx;
  line-height: 1.8;
  font-size: 26rpx;
  color: #244b38;
  background: #e5edda;
  border: 1rpx solid #a7bd78;
  border-radius: 14rpx;
}
.clarification-choice[disabled] {
  opacity: 0.5;
}
.dish-card {
  padding: 22rpx;
  border-radius: 22rpx;
  background: white;
  margin-top: 14rpx;
  border: 1rpx solid #e8e9e2;
}
.dish-main {
  display: flex;
  gap: 22rpx;
}
.dish-image {
  width: 132rpx;
  height: 132rpx;
  border-radius: 16rpx;
  flex-shrink: 0;
}
.dish-info {
  flex: 1;
}
.dish-name {
  font-weight: 600;
  font-size: 30rpx;
}
.dish-description {
  color: #898c83;
  font-size: 24rpx;
  margin: 9rpx 0;
}
.price {
  color: #9b562e;
  font-weight: 600;
  font-size: 30rpx;
}
.unit {
  font-size: 22rpx;
  color: #a0a196;
  font-weight: 400;
}
.choose {
  background: #f0f4e9;
  color: #47603d;
  font-size: 25rpx;
  margin-top: 20rpx;
  border-radius: 14rpx;
}
button::after {
  border: 0;
}
.thinking,
.notice {
  color: #92968a;
  font-size: 23rpx;
  line-height: 1.6;
  padding: 24rpx 0;
}
.error {
  padding: 20rpx;
  color: #ad4f32;
  background: #fff0e8;
  font-size: 26rpx;
  border-radius: 18rpx;
}
.error button {
  display: block;
  margin-top: 12rpx;
}
.end {
  height: 15rpx;
}
.composer {
  background: #fff;
  padding: 20rpx 28rpx calc(22rpx + env(safe-area-inset-bottom));
  border-top: 1rpx solid #e6e8e0;
}
.toolbar {
  display: flex;
  justify-content: space-between;
  color: #69805b;
  font-size: 23rpx;
  margin-bottom: 20rpx;
}
.input-row {
  display: flex;
  gap: 15rpx;
  align-items: center;
}
.input {
  flex: 1;
  background: #f5f6f0;
  padding: 20rpx;
  border-radius: 15rpx;
  font-size: 27rpx;
}
.send {
  background: #344c33;
  color: #fff;
  font-size: 25rpx;
  padding: 0 26rpx;
  margin: 0;
}
.overlay {
  position: fixed;
  inset: 0;
  background: rgba(20, 30, 20, 0.4);
  display: flex;
  align-items: flex-end;
  z-index: 9999;
}
.sheet {
  background: #fff;
  width: 100%;
  border-radius: 32rpx 32rpx 0 0;
  padding: 36rpx 30rpx calc(30rpx + env(safe-area-inset-bottom));
}
.sheet-title {
  font-size: 34rpx;
  font-weight: 600;
  display: flex;
  justify-content: space-between;
}
.flavor-list {
  max-height: 500rpx;
  margin: 28rpx 0;
}
.flavor {
  margin: 22rpx 0;
}
.flavor-title {
  font-size: 27rpx;
  margin-bottom: 15rpx;
}
.options {
  display: flex;
  flex-wrap: wrap;
  gap: 14rpx;
}
.option {
  background: #f4f4ef;
  padding: 15rpx 25rpx;
  border-radius: 15rpx;
  font-size: 25rpx;
}
.option.active {
  background: #344c33;
  color: #fff;
}
.sheet-actions {
  display: flex;
  gap: 20rpx;
}
.sheet-actions button {
  flex: 1;
  font-size: 29rpx;
}
.confirm {
  background: #344c33;
  color: white;
}
</style>

<style scoped>
/* Codex frontend-design: campus visual refresh */
.bubble {
  border: 1rpx solid #e5eadf;
  line-height: 1.8;
}
.user .bubble {
  background: #e5eddc;
  border-color: #d9e4ce;
}
.dish-card {
  border-radius: 20rpx;
  padding: 24rpx;
  box-shadow: 0 6rpx 20rpx rgba(45, 62, 38, 0.035);
}
.dish-info {
  min-width: 0;
}
.dish-name {
  color: #263c2b;
}
.dish-description {
  color: #6c7567;
  overflow-wrap: break-word;
}
.choose {
  min-height: 76rpx;
  line-height: 76rpx;
}
.chip {
  padding: 18rpx 24rpx;
}
.composer {
  border-top-color: #dfe6d7;
}
.send {
  border-radius: 14rpx;
}
.send[disabled] {
  opacity: 0.5;
}
.sheet {
  box-sizing: border-box;
  max-height: 85vh;
  overflow-y: auto;
}
.sheet-title {
  gap: 20rpx;
}
.notice {
  color: #6e7768;
}
.toolbar {
  min-height: 48rpx;
  align-items: center;
}
</style>

<style scoped>
/* Campus identity: touch-first visual redesign */
.assistant-page {
  background: #edf2e7;
}
.intro {
  background: #244b38;
  padding: 30rpx;
  border-radius: 24rpx;
  margin-bottom: 32rpx;
}
.intro .eyebrow {
  color: #dceda5;
  letter-spacing: 3rpx;
}
.intro .headline {
  color: #fff;
  font-size: 40rpx;
}
.intro .subtitle {
  color: #d5e2ca;
  line-height: 1.7;
}
.intro .chip {
  background: #e5edda;
  color: #29472f;
  border: 0;
  border-radius: 12rpx;
}
.user .bubble {
  background: #dce9bb;
  color: #253d2a;
  border-color: #d1dfb3;
}
.bubble {
  border-radius: 20rpx;
  box-shadow: 0 4rpx 12rpx rgba(30, 50, 25, 0.025);
}
.dish-card {
  border-left: 6rpx solid #a7bd78;
}
.choose {
  background: #244b38;
  color: white;
  border-radius: 14rpx;
}
.composer {
  background: #fffdf7;
}
.send {
  background: #244b38;
}
.price {
  color: #a24f2f;
}
.speaker {
  color: #55684b;
}
.sheet {
  background: #fffdf7;
}
.option.active {
  background: #244b38;
}
</style>
