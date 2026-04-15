module.exports = {
  presets: [['@vue/cli-plugin-babel/preset', {
    // 微信小程序没有原生 DOMException；该 stack 补丁会在启动时读取 undefined.prototype。
    exclude: process.env.UNI_PLATFORM === 'mp-weixin' ? ['web.dom-exception.stack'] : []
  }]]
}
