// Exercise the actual Vue component with a deterministic server stub.
const fs = require('node:fs'),
  vm = require('node:vm'),
  assert = require('node:assert/strict')
const root = require('node:path').resolve(__dirname, '..')
const source = fs
  .readFileSync(root + '/pages/assistant/index.vue', 'utf8')
  .match(/<script>([\s\S]*?)<\/script>/)[1]
const calls = [],
  storage = new Map(),
  sessions = new Map()
let failure = false,
  sequence = 0,
  chats = 0
const reply = {
  reply: '几个人吃？',
  dishes: [{ id: '1', name: '鸡肉饭', price: 23 }],
  choices: ['1人吃', '2～3人吃'],
}
const sandbox = {
  request: async args => {
    calls.push(args)
    if (args.url === '/user/shop/status') return { data: 1 }
    if (args.url === '/user/ai/sessions') {
      if (args.method === 'POST') {
        if (!sessions.has(args.params.sessionId))
          sessions.set(args.params.sessionId, {
            id: args.params.sessionId,
            title: '新对话',
            cursor: ++sequence,
            messages: [],
          })
        return { data: { sessionId: args.params.sessionId } }
      }
      return {
        data: {
          sessions: [...sessions.values()].reverse().map(({ messages, ...s }) => s),
          hasMore: false,
        },
      }
    }
    if (args.url.endsWith('/messages')) {
      const session = sessions.get(args.url.split('/')[4])
      if (!session) throw { msg: '对话不存在或无权访问' }
      const rows = session.messages.filter(m => !args.params.before || m.id < args.params.before)
      return {
        data: { messages: JSON.parse(JSON.stringify(rows.slice(-30))), hasMore: rows.length > 30 },
      }
    }
    if (args.method === 'DELETE') {
      sessions.delete(args.url.split('/')[4])
      return { data: '已删除' }
    }
    if (args.url === '/user/ai/cart') return { data: '已加入购物车' }
    if (args.url === '/user/ai/chat') {
      chats++
      if (failure) throw { msg: '临时断网' }
      const { sessionId, requestId, message } = args.params
      const session = sessions.get(sessionId)
      if (!session.messages.some(m => m.requestId === requestId)) {
        session.messages.push({
          id: ++sequence,
          role: 'user',
          content: message,
          requestId,
          status: 'completed',
        })
        session.messages.push({
          id: ++sequence,
          role: 'assistant',
          content: reply.reply,
          requestId,
          status: 'completed',
          dishes: reply.dishes,
          choices: reply.choices,
        })
      }
      return { data: { ...reply, sessionId, requestId } }
    }
    throw Error('Unexpected route: ' + args.url)
  },
  uni: {
    showToast() {},
    navigateBack() {},
    showModal({ success }) {
      success({ confirm: true })
    },
    getStorageSync: key => (storage.has(key) ? JSON.parse(storage.get(key)) : ''),
    setStorageSync: (key, value) => storage.set(key, JSON.stringify(value)),
  },
}
vm.createContext(sandbox)
vm.runInContext(
  source.replace(/^import .*$/gm, '').replace('export default', 'component ='),
  sandbox,
)
const component = sandbox.component
function page() {
  const p = {
    ...component.data(),
    $store: { state: { token: 'test', userId: 101, selectedShop: { id: 1 } } },
    $nextTick: fn => fn(),
    $set: (obj, key, value) => {
      obj[key] = value
    },
  }
  for (const [name, fn] of Object.entries(component.methods)) p[name] = fn.bind(p)
  Object.defineProperty(p, 'canAdd', { get: () => component.computed.canAdd.call(p) })
  return p
}
const tick = () => new Promise(resolve => setImmediate(resolve))
;(async () => {
  const p = page()
  await component.onLoad.call(p)
  assert.equal(p.ready, true)
  await p.send('200元，想吃辣的')
  const originalSession = p.sessionId
  assert.equal(p.messages.length, 2)
  const chatCall = calls.find(c => c.url === '/user/ai/chat')
  assert.equal(chatCall.params.sessionId, originalSession)
  assert.equal(chatCall.params.history, undefined)
  assert.ok(chatCall.params.requestId)
  p.draft = '未发送草稿'
  component.onHide.call(p)
  const saved = JSON.parse(storage.get(p.historyKey))
  assert.equal(saved.messages, undefined)
  const restored = page()
  await component.onLoad.call(restored)
  assert.equal(restored.messages.length, 2)
  assert.equal(restored.messages[1].choices[1], '2～3人吃')
  assert.equal(restored.draft, '未发送草稿')
  const before = chats
  const event = { currentTarget: { dataset: { messageIndex: 1, choiceIndex: 1 } } }
  restored.chooseAnswer(event)
  restored.chooseAnswer(event)
  await tick()
  assert.equal(chats, before + 1)
  assert.equal(calls.filter(c => c.url === '/user/ai/chat').at(-1).params.message, '2～3人吃')
  restored.chooseAnswer(event)
  await tick()
  assert.equal(chats, before + 1)
  failure = true
  await restored.send('换一道')
  const failedId = restored.pending.requestId
  const interrupted = page()
  await component.onLoad.call(interrupted)
  assert.equal(interrupted.pending.requestId, failedId)
  failure = false
  await interrupted.retry()
  assert.equal(calls.filter(c => c.url === '/user/ai/chat').at(-1).params.requestId, failedId)
  assert.equal(interrupted.messages.filter(m => m.content === '换一道').length, 1)
  assert.equal(interrupted.pending, null)
  await interrupted.reset()
  assert.notEqual(interrupted.sessionId, originalSession)
  assert.equal(interrupted.messages.length, 0)
  assert.equal(sessions.get(originalSession).messages.length, 6)
  await interrupted.openHistory()
  assert.equal(interrupted.sessions.length, 2)
  await interrupted.openSession({ currentTarget: { dataset: { sessionId: originalSession } } })
  assert.equal(interrupted.messages.length, 6)
  interrupted.chooseFromCard({ currentTarget: { dataset: { messageIndex: 1, dishIndex: 0 } } })
  assert.equal(interrupted.selected.id, '1')
  await interrupted.add()
  assert.equal(calls.at(-1).url, '/user/ai/cart')
  interrupted.deleteSession({ currentTarget: { dataset: { sessionId: originalSession } } })
  await tick()
  assert.equal(sessions.has(originalSession), false)
  assert.equal(interrupted.messages.length, 0)
  assert.equal(interrupted.sessionId, '')
  const count = calls.length
  interrupted.$store.state.token = ''
  await interrupted.send('未登录')
  assert.equal(calls.length, count)
  console.log(
    'PASS: server history restore, draft-only storage, contextual choices, retry IDs, sessions, deletion, cart and login guard',
  )
})().catch(err => {
  console.error(err)
  process.exitCode = 1
})
