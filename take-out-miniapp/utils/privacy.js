// Use WeChat's configured privacy contract before calling a protected location API.
export function ensureLocationPrivacy() {
  return new Promise((resolve, reject) => {
    if (typeof wx === 'undefined' || typeof wx.requirePrivacyAuthorize !== 'function') {
      reject({ msg: '微信版本暂不支持隐私授权，请更新微信后重试' })
      return
    }
    wx.requirePrivacyAuthorize({
      success: resolve,
      fail: () => reject({ msg: '尚未同意位置相关隐私授权，可继续浏览和点餐' }),
    })
  })
}
export function openPrivacyContract() {
  if (typeof wx !== 'undefined' && typeof wx.openPrivacyContract === 'function') {
    wx.openPrivacyContract({
      fail: () => uni.showToast({ title: '隐私指引暂未配置，请联系运营方', icon: 'none' }),
    })
  }
}
