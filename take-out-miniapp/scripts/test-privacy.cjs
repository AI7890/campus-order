const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict')
let allowed=false,calls=0
const context={wx:{requirePrivacyAuthorize(o){calls++;allowed?o.success():o.fail()}},uni:{}}
vm.createContext(context);vm.runInContext(fs.readFileSync(__dirname+'/../utils/privacy.js','utf8').replace(/export function/g,'function'),context)
;(async()=>{
 await assert.rejects(context.ensureLocationPrivacy(),e=>e.msg.includes('尚未同意'))
 allowed=true;await context.ensureLocationPrivacy();assert.equal(calls,2)
 context.wx={};await assert.rejects(context.ensureLocationPrivacy(),e=>e.msg.includes('更新微信'))
 console.log('PASS: location privacy denial, consent and unsupported-version handling')
})().catch(e=>{console.error(e);process.exitCode=1})
