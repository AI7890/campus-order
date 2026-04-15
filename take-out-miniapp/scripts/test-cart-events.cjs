const fs = require('fs')
const path = require('path')
const vm = require('vm')
const assert = require('assert')
const source = fs.readFileSync(path.join(__dirname, '../pages/index/index.js'), 'utf8')
const add = source.slice(source.indexOf('    async addDishAction'), source.indexOf('    // 加入购物车\n    addShop'))
const sub = source.slice(source.indexOf('    async redDishAction'), source.indexOf('    // 清空购物车'))
let sent, error = false, toast = ''
const api = async p => { sent = p; if (error) throw { msg: '测试失败' }; return { code: 1 } }
const context = { newAddShoppingCartAdd: api, newShoppingCartSub: api, uni: { showToast: o => { toast = o.title } } }
const methods = vm.runInNewContext('({' + add + sub + '})', context)
const page = { ...methods, openMoreNormPop: false, flavorDataes: [], orderListDataes: [], getTableOrderDishListes() {}, getDishListDataes() {} }
;(async () => {
 for (const method of ['addDishAction', 'redDishAction']) {
  await page[method]({ obj: { dishId: 12, dishFlavor: '微辣,少盐' }, item: '购物车' })
  assert.equal(sent.dishId, 12); assert.equal(sent.dishFlavor, '微辣,少盐')
  await page[method]({ obj: { setmealId: 9 }, item: '购物车' })
  assert.equal(sent.setmealId, 9)
  await page[method]({ obj: { id: 7, type: 1, flavorRemark: '["微辣","少盐"]' }, item: '普通' })
  assert.equal(sent.dishId, 7); assert.equal(sent.dishFlavor, '微辣,少盐')
 }
 error = true
 await page.redDishAction({ dishId: 12 }, '购物车')
 assert.equal(toast, '测试失败')
 console.log('PASS: cart and detail payloads, dish/setmeal IDs, flavor matching, error feedback')
})().catch(e => { console.error(e); process.exit(1) })
