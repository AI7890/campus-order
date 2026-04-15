const net = require('node:net')
function validateReleaseConfig(env) {
  const errors = []
  try {
    const url = new URL(env.VUE_APP_API_BASE_URL || '')
    if (url.protocol !== 'https:' || url.username || url.password || url.port || url.search || url.hash ||
      net.isIP(url.hostname.replace(/^\[|\]$/g,'')) || !url.hostname.includes('.') ||
      /(^|\.)(localhost|local|test|invalid|example\.com)$/.test(url.hostname) || /\.(local|test|invalid)$/.test(url.hostname)) throw Error()
  } catch (_) { errors.push('VUE_APP_API_BASE_URL 必须为正式 HTTPS 域名，不可使用本机、IP、示例域名或自定义端口') }
  if (!/^wx[a-f0-9]{16}$/i.test(env.WECHAT_APP_ID || '')) errors.push('WECHAT_APP_ID 必须填写该正式小程序的 AppID')
  return errors
}
module.exports = { validateReleaseConfig }
