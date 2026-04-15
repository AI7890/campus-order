import Vue from 'vue'
import App from './App'
import store from './store'
import { installAuth } from './utils/auth'
installAuth(Vue)
import "@/styles/common.scss"
// 1
Vue.config.productionTip = false
Vue.prototype.$store = store

App.mpType = 'app'

const app = new Vue({
	store,
    ...App
})
app.$mount()
