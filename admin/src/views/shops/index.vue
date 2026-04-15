<template>
  <div class="shops-page">
    <div class="heading">
      <div>
        <h2>店铺管理</h2>
        <p>管理平台店铺、商户账号和首页展示。</p>
      </div>
      <div v-if="!sortMode">
        <el-button @click="bannerVisible = true">首页轮播广告</el-button
        ><el-button type="primary" @click="edit()">新增店铺</el-button>
      </div>
    </div>
    <div class="overview">
      <div>
        <strong>{{ shops.length }}</strong
        ><span>全部店铺</span>
      </div>
      <div>
        <strong>{{ shops.filter((s) => s.status === 1).length }}</strong
        ><span>营业中</span>
      </div>
      <div>
        <strong>{{ shops.filter((s) => s.status !== 1).length }}</strong
        ><span>休息中</span>
      </div>
    </div>
    <div class="filters" v-if="!sortMode">
      <el-input
        v-model="query"
        clearable
        prefix-icon="el-icon-search"
        placeholder="搜索店铺名称或地址"
      /><el-select v-model="statusFilter"
        ><el-option label="全部状态" value="all" /><el-option
          label="营业中"
          value="open" /><el-option label="休息中" value="closed" /></el-select
      ><el-button :disabled="shops.length < 2" @click="startSort">调整展示顺序</el-button>
    </div>
    <div v-if="sortMode" class="sort-toolbar">
      <span>{{ sortDirty ? '有未保存的排序调整' : '拖动手柄，或用前移、后移调整顺序' }}</span>
      <div>
        <el-button size="small" :disabled="sorting" @click="cancelSort">取消</el-button
        ><el-button
          type="primary"
          size="small"
          :disabled="!sortDirty"
          :loading="sorting"
          @click="saveOrder"
          >保存排序</el-button
        >
      </div>
    </div>
    <div v-loading="loading" class="shop-grid">
      <article
        v-for="(s, index) in displayedShops"
        :key="s.id"
        class="shop-card"
        @dragover.prevent
        @drop.prevent="dropAt(index)"
      >
        <div v-if="sortMode" class="sort-controls">
          <span
            draggable="true"
            class="drag-handle"
            @dragstart="dragStart($event, index)"
            @dragend="dragIndex = null"
            >⠿ 拖动排序</span
          >
          <div>
            <el-button
              type="text"
              :disabled="index === 0 || sorting"
              @click="move(index, index - 1)"
              >前移</el-button
            ><el-button
              type="text"
              :disabled="index === shops.length - 1 || sorting"
              @click="move(index, index + 1)"
              >后移</el-button
            >
          </div>
        </div>
        <img :src="s.image || '/shop-default.svg'" @error="fallback" :alt="s.name" />
        <div class="body">
          <el-tag :type="s.status === 1 ? 'success' : 'info'">{{
            s.status === 1 ? '营业中' : '休息中'
          }}</el-tag>
          <h3>{{ s.name }}</h3>
          <p>{{ s.address }}</p>
          <p>{{ s.phone || '尚未设置电话' }}</p>
          <div v-if="!sortMode" class="actions">
            <el-button size="small" type="primary" @click="manage(s)">管理此店</el-button
            ><el-button size="small" @click="edit(s)">编辑</el-button
            ><el-button size="small" @click="accounts(s)">商户账号</el-button
            ><el-button size="small" type="text" class="delete" @click="remove(s)">删除</el-button>
          </div>
        </div>
      </article>
    </div>
    <div v-if="!loading && !displayedShops.length" class="empty">
      <h3>{{ shops.length ? '没有匹配的店铺' : '还没有店铺' }}</h3>
      <p>{{ shops.length ? '试试其他名称或状态。' : '创建第一家店铺，再为商户分配账号。' }}</p>
      <el-button
        v-if="shops.length"
        @click="
          query = ''
          statusFilter = 'all'
        "
        >清除筛选</el-button
      >
    </div>
    <banner-manager :visible.sync="bannerVisible" :shops="shops" />
    <el-dialog :title="form.id ? '编辑店铺' : '新增店铺'" :visible.sync="visible" width="600px">
      <el-form label-width="90px"
        ><el-form-item label="店铺名称"
          ><el-input v-model="form.name" maxlength="80"
        /></el-form-item>
        <el-form-item label="店铺图片"
          ><el-input v-model="form.image" placeholder="图片地址，或使用下方上传" /><input
            type="file"
            accept="image/*"
            @change="upload"
          /><small>未上传时使用默认店铺图片</small></el-form-item
        >
        <el-form-item label="店铺介绍"
          ><el-input v-model="form.description" maxlength="500" /></el-form-item
        ><el-form-item label="联系电话"
          ><el-input v-model="form.phone" maxlength="32"
        /></el-form-item>
        <el-form-item label="地址"
          ><el-input v-model="form.address" maxlength="255"
        /></el-form-item>
        <el-form-item label="经度、纬度"
          ><small>填写该店铺实际坐标，用于位置与骑行距离查询。</small
          ><el-input-number
            v-model="form.longitude"
            :min="-180"
            :max="180"
            :precision="6" /><el-input-number
            v-model="form.latitude"
            :min="-90"
            :max="90"
            :precision="6"
        /></el-form-item>
        <el-form-item label="营业状态"
          ><el-switch
            v-model="form.status"
            :active-value="1"
            :inactive-value="0"
            active-text="营业中"
            inactive-text="休息中"
        /></el-form-item> </el-form
      ><span slot="footer"
        ><el-button @click="visible = false">取消</el-button
        ><el-button type="primary" :loading="saving" @click="save">保存</el-button></span
      >
    </el-dialog>
    <el-dialog
      :title="accountShop.name + ' · 商户账号'"
      :visible.sync="accountVisible"
      width="650px"
    >
      <el-table :data="merchants"
        ><el-table-column prop="username" label="账号" /><el-table-column
          prop="name"
          label="姓名"
        /><el-table-column label="状态"
          ><template slot-scope="scope"
            >{{ scope.row.status === 1 ? '启用' : '禁用' }}
            <el-button type="text" @click="toggle(scope.row)">{{
              scope.row.status === 1 ? '禁用' : '启用'
            }}</el-button></template
          ></el-table-column
        ></el-table
      >
      <h3>创建商户账号</h3>
      <el-form label-width="85px"
        ><el-form-item label="账号"
          ><el-input
            v-model="merchant.username"
            placeholder="3—32位字母、数字或下划线" /></el-form-item
        ><el-form-item label="姓名"><el-input v-model="merchant.name" /></el-form-item
        ><el-form-item label="初始密码"
          ><el-input
            v-model="merchant.password"
            type="password"
            show-password
            placeholder="8—72位" /></el-form-item
        ><el-form-item label="手机号"><el-input v-model="merchant.phone" /></el-form-item
      ></el-form>
      <p>该账号只能管理此店铺。请单独告知商户账号和初始密码。</p>
      <span slot="footer"
        ><el-button :loading="saving" type="primary" @click="createAccount"
          >创建账号</el-button
        ></span
      >
    </el-dialog>
  </div>
</template>
<script>
import request from '@/utils/request'
import BannerManager from './BannerManager.vue'
import { tenant, selectShop } from '@/utils/tenant'
export default {
  components: { BannerManager },
  data() {
    return {
      shops: [],
      query: '',
      statusFilter: 'all',
      sortMode: false,
      sortSnapshot: [],
      bannerVisible: false,
      sortDirty: false,
      sorting: false,
      dragIndex: null,
      loading: false,
      saving: false,
      visible: false,
      form: {},
      accountVisible: false,
      accountShop: {},
      merchants: [],
      merchant: {},
    }
  },
  computed: {
    displayedShops() {
      if (this.sortMode) return this.shops
      const q = this.query.trim().toLowerCase()
      return this.shops.filter(
        (s) =>
          (s.name + ' ' + s.address).toLowerCase().includes(q) &&
          (this.statusFilter === 'all' ||
            (this.statusFilter === 'open' ? s.status === 1 : s.status !== 1)),
      )
    },
  },
  beforeRouteLeave(to, from, next) {
    if (!this.sortDirty) return next()
    this.$confirm('排序还未保存，离开将放弃本次调整。', '未保存的排序', {
      confirmButtonText: '放弃并离开',
      cancelButtonText: '继续编辑',
    })
      .then(() => next())
      .catch(() => next(false))
  },
  created() {
    this.load()
  },
  methods: {
    startSort() {
      this.sortSnapshot = [...this.shops]
      this.sortMode = true
      this.sortDirty = false
    },
    cancelSort() {
      this.shops = [...this.sortSnapshot]
      this.sortMode = false
      this.sortDirty = false
    },
    dragStart(e, index) {
      if (this.sorting || !this.sortMode) {
        e.preventDefault()
        return
      }
      this.dragIndex = index
      e.dataTransfer.effectAllowed = 'move'
      e.dataTransfer.setData('text/plain', String(index))
    },
    dropAt(index) {
      if (this.sortMode && this.dragIndex !== null) this.move(this.dragIndex, index)
      this.dragIndex = null
    },
    move(from, to) {
      if (this.sorting || to < 0 || to >= this.shops.length || from === to) return
      const item = this.shops.splice(from, 1)[0]
      this.shops.splice(to, 0, item)
      this.sortDirty = true
    },
    async saveOrder() {
      if (this.sorting) return
      this.sorting = true
      try {
        await this.api(
          '/shops/display-order',
          'put',
          this.shops.map((s) => s.id),
        )
        tenant.shops = [...this.shops]
        this.sortDirty = false
        this.sortMode = false
        this.$message.success('排序已保存，小程序刷新后生效')
      } catch (e) {
        this.error(e)
      } finally {
        this.sorting = false
      }
    },
    async api(url, method = 'get', data) {
      const r = await request({ url, method, data })
      if (r.data.code !== 1) throw Error(r.data.msg || '操作失败')
      return r.data.data
    },
    error(e) {
      this.$message.error(
        (e.response && e.response.data && e.response.data.msg) || e.message || '操作失败',
      )
    },
    fallback(e) {
      e.target.onerror = null
      e.target.src = '/shop-default.svg'
    },
    async load() {
      this.loading = true
      try {
        this.shops = await this.api('/shops')
        this.sortDirty = false
        tenant.shops = this.shops
        if (!this.shops.some((s) => String(s.id) === tenant.shopId))
          selectShop(this.shops.length ? this.shops[0].id : '')
      } catch (e) {
        this.error(e)
      } finally {
        this.loading = false
      }
    },
    edit(s) {
      this.form = s
        ? { ...s }
        : {
            name: '',
            image: '',
            description: '',
            phone: '',
            address: '',
            longitude: undefined,
            latitude: undefined,
            status: 0,
          }
      this.visible = true
    },
    async save() {
      if (this.saving) return
      this.saving = true
      try {
        await this.api(
          '/shops' + (this.form.id ? '/' + this.form.id : ''),
          this.form.id ? 'put' : 'post',
          this.form,
        )
        this.visible = false
        await this.load()
        this.$message.success('店铺已保存')
      } catch (e) {
        this.error(e)
      } finally {
        this.saving = false
      }
    },
    manage(s) {
      selectShop(s.id)
      window.location.hash = '/dashboard'
      window.location.reload()
    },
    async remove(s) {
      try {
        await this.$confirm(
          '删除后店铺不再展示，商户账号将停用，历史订单保留。确认删除“' + s.name + '”？',
          '删除店铺',
          { type: 'warning' },
        )
        await this.api('/shops/' + s.id, 'delete')
        await this.load()
      } catch (e) {
        if (e !== 'cancel' && e !== 'close') this.error(e)
      }
    },
    async accounts(s) {
      this.accountShop = s
      this.merchant = { username: '', name: '', password: '', phone: '' }
      try {
        this.merchants = await this.api('/shops/' + s.id + '/merchants')
        this.accountVisible = true
      } catch (e) {
        this.error(e)
      }
    },
    async createAccount() {
      if (this.saving) return
      this.saving = true
      try {
        await this.api('/shops/' + this.accountShop.id + '/merchants', 'post', this.merchant)
        await this.accounts(this.accountShop)
        this.$message.success('商户账号已创建')
      } catch (e) {
        this.error(e)
      } finally {
        this.saving = false
      }
    },
    async toggle(m) {
      try {
        await this.api('/shops/' + this.accountShop.id + '/merchants/' + m.id + '/status', 'put', {
          status: m.status === 1 ? 0 : 1,
        })
        await this.accounts(this.accountShop)
      } catch (e) {
        this.error(e)
      }
    },
    async upload(e) {
      const file = e.target.files[0]
      if (!file) return
      const data = new FormData()
      data.append('file', file)
      try {
        this.form.image = await this.api('/common/upload', 'post', data)
      } catch (e) {
        this.error(e)
      }
    },
  },
}
</script>
<style scoped>
.shops-page {
  padding: 28px;
  max-width: 1600px;
  margin: auto;
}
.heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 24px;
}
.heading h2 {
  margin: 0 0 12px;
}
.heading p,
.body p {
  color: #777;
  line-height: 1.6;
  margin: 12px 0;
}
.shop-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 320px));
  gap: 18px;
  margin-top: 24px;
}
.shop-card {
  background: white;
  border-radius: 12px;
  overflow: hidden;
  border: 1px solid #eee;
}
.shop-card > img {
  width: 100%;
  height: 112px;
  object-fit: cover;
  display: block;
}
.body {
  padding: 14px;
}
.body h3 {
  font-size: 18px;
  margin: 10px 0;
}
.body p {
  font-size: 13px;
  margin: 8px 0;
}
.body .el-tag {
  height: 24px;
  line-height: 22px;
}
.actions {
  margin-top: 12px;
}
.actions .el-button {
  padding: 9px 10px;
}
.actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.actions .el-button {
  margin: 0;
}
.delete {
  color: #c64738;
}
small {
  color: #888;
  display: block;
  margin-top: 8px;
}
.sort-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 18px;
  color: #888;
  font-size: 13px;
}
.sort-controls {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6px 12px;
  background: #fafbf8;
}
.sort-controls .el-button {
  padding: 6px;
  font-size: 12px;
}
.drag-handle {
  cursor: grab;
  color: #75816d;
  font-size: 12px;
  user-select: none;
}
.overview {
  display: flex;
  gap: 36px;
  background: white;
  border: 1px solid #edf0ea;
  border-radius: 12px;
  padding: 18px 24px;
  margin: 22px 0;
}
.overview > div {
  display: flex;
  align-items: baseline;
  gap: 12px;
}
.overview strong {
  font-size: 26px;
  color: #344c33;
}
.overview span {
  font-size: 13px;
  color: #737b70;
}
.filters {
  display: flex;
  gap: 12px;
  align-items: center;
}
.filters > .el-input {
  max-width: 320px;
}
.filters > .el-select {
  width: 140px;
}
.filters > .el-button {
  margin-left: auto;
}
.empty {
  padding: 60px;
  text-align: center;
  color: #7d8578;
}
.empty h3 {
  color: #344c33;
}
.sort-toolbar {
  background: #fff9e7;
  padding: 12px 16px;
  border-radius: 8px;
}
.sort-controls {
  background: #fff9e7;
}
</style>

<style scoped>
/* Codex frontend-design: campus visual refresh */
.shops-page {
  background: #f5f6f1;
}
.heading h2 {
  color: #263c2b;
  font-size: 26px;
  letter-spacing: 1px;
}
.heading p {
  color: #707b6a;
  line-height: 1.7;
}
.shop-card {
  border: 1px solid #e1e7da;
  border-radius: 14px;
  box-shadow: 0 4px 16px rgba(35, 54, 32, 0.04);
}
.shop-card h3 {
  color: #263c2b;
}
.shop-card .body {
  padding: 18px;
}
.toolbar {
  border-radius: 12px;
}
.empty {
  color: #697461;
  padding: 48px 24px;
}
.actions {
  flex-wrap: wrap;
  row-gap: 8px;
}
</style>
