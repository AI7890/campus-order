// 开发者工具和手机均可使用电脑局域网地址（手机须与电脑同网）。
// 仅在电脑开发者工具调试时，也可把下方地址改为 http://localhost:8080。
// 换 Wi-Fi 后核对电脑 IP；正式上线改为已配置的 HTTPS 服务域名。
export const baseUrl = process.env.VUE_APP_API_BASE_URL || 'http://localhost:8080'

export function releaseConfigError() {
  if (typeof wx !== 'undefined' && wx.getAccountInfoSync) {
    const info = wx.getAccountInfoSync()
    if (
      info.miniProgram &&
      info.miniProgram.envVersion === 'release' &&
      !/^https:\/\//.test(baseUrl)
    )
      return '正式版服务地址尚未配置，请联系运营方'
  }
  return ''
}
