const assert=require('node:assert/strict'),{validateReleaseConfig}=require('./release-config.cjs')
const app={WECHAT_APP_ID:'wx' + 'a'.repeat(16)}
for(const url of ['http://localhost:8080','https://127.0.0.1','https://192.168.0.1','https://[::1]','https://example.com','https://api.local','https://api.example.com:8443','https://user:password@api.myservice.cn']) {
 assert(validateReleaseConfig({...app,VUE_APP_API_BASE_URL:url}).length>0,url)
}
assert.equal(validateReleaseConfig({...app,VUE_APP_API_BASE_URL:'https://api.myservice.cn'}).length,0)
assert(validateReleaseConfig({VUE_APP_API_BASE_URL:'https://api.myservice.cn'}).length)
console.log('PASS: release rejects local/HTTP/invalid app configuration')
