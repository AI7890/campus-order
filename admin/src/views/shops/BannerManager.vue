<template>
  <el-dialog
    title="首页轮播广告"
    :visible="visible"
    @update:visible="$emit('update:visible', $event)"
    width="850px"
    @open="load"
  >
    <p>仅开发者可配置。数字越小越靠前；启用后展示在小程序首页，点击进入关联店铺。</p>
    <el-table :data="banners"
      ><el-table-column label="图片" width="110"
        ><template slot-scope="s"
          ><img
            :src="s.row.image || s.row.shopImage || '/shop-default.svg'"
            style="width: 90px; height: 45px; object-fit: cover" /></template></el-table-column
      ><el-table-column prop="title" label="标题" /><el-table-column
        prop="shopName"
        label="店铺"
      /><el-table-column prop="sortOrder" label="顺序" width="60" /><el-table-column
        label="状态"
        width="90"
        ><template slot-scope="s">{{
          s.row.shopDeleted ? '店铺已删除' : s.row.enabled ? '启用' : '停用'
        }}</template></el-table-column
      ><el-table-column label="操作" width="110"
        ><template slot-scope="s"
          ><el-button type="text" @click="form = { ...s.row }">编辑</el-button
          ><el-button type="text" @click="remove(s.row)">删除</el-button></template
        ></el-table-column
      ></el-table
    >
    <h3>
      {{ form.id ? '编辑广告' : '新增广告' }}
      <el-button v-if="form.id" type="text" @click="reset">改为新增</el-button>
    </h3>
    <el-form label-width="90px"
      ><el-form-item label="广告标题"><el-input v-model="form.title" maxlength="80" /></el-form-item
      ><el-form-item label="广告图片"
        ><el-input v-model="form.image" clearable placeholder="选填，留空使用关联店铺照片" /><input
          type="file"
          accept="image/*"
          @change="upload"
        /><small
          >不上传时使用店铺照片，并随店铺照片更新。建议横图，比例约 2.7:1。真机访问需使用可访问的
          HTTPS 图片地址。</small
        ></el-form-item
      ><el-form-item label="关联店铺"
        ><el-select v-model="form.shopId" placeholder="选择店铺"
          ><el-option
            v-for="s in shops"
            :key="s.id"
            :value="s.id"
            :label="s.name" /></el-select></el-form-item
      ><el-form-item label="展示顺序"
        ><el-input-number
          v-model="form.sortOrder"
          :min="0"
          :max="100000"
          :precision="0" /></el-form-item
      ><el-form-item label="启用"
        ><el-switch v-model="form.enabled" :active-value="1" :inactive-value="0" /></el-form-item
    ></el-form>
    <span slot="footer"
      ><el-button @click="$emit('update:visible', false)">关闭</el-button
      ><el-button type="primary" :loading="saving || uploading" @click="save"
        >保存广告</el-button
      ></span
    >
  </el-dialog>
</template>
<script>
import request from '@/utils/request'
export default {
  props: { visible: Boolean, shops: { type: Array, default: () => [] } },
  data() {
    return {
      banners: [],
      form: { title: '', image: '', shopId: null, enabled: 1, sortOrder: 0 },
      saving: false,
      uploading: false,
    }
  },
  methods: {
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
    reset() {
      this.form = { title: '', image: '', shopId: null, enabled: 1, sortOrder: 0 }
    },
    async load() {
      try {
        this.banners = await this.api('/shops/banners')
      } catch (e) {
        this.error(e)
      }
    },
    async upload(e) {
      const file = e.target.files[0]
      if (!file) return
      this.uploading = true
      try {
        const data = new FormData()
        data.append('file', file)
        this.form.image = await this.api('/common/upload', 'post', data)
      } catch (e) {
        this.error(e)
      } finally {
        this.uploading = false
        e.target.value = ''
      }
    },
    async save() {
      if (this.saving || this.uploading) return
      if (!this.form.title.trim() || !this.form.shopId)
        return this.$message.warning('请填写标题并选择店铺')
      this.saving = true
      try {
        await this.api('/shops/banners', 'post', this.form)
        this.reset()
        await this.load()
        this.$message.success('广告已保存')
      } catch (e) {
        this.error(e)
      } finally {
        this.saving = false
      }
    },
    async remove(row) {
      try {
        await this.$confirm('确认删除此广告？', '删除广告')
        await this.api('/shops/banners/' + row.id, 'delete')
        if (this.form.id === row.id) this.reset()
        await this.load()
      } catch (e) {
        if (e !== 'cancel' && e !== 'close') this.error(e)
      }
    },
  },
}
</script>
<style scoped>
p,
small {
  color: #888;
}
small {
  display: block;
  margin-top: 6px;
}
</style>
