const fs=require('fs'),vm=require('vm'),assert=require('assert/strict');
const source=fs.readFileSync(__dirname+'/../pages/shops/index.vue','utf8').split('<script>')[1].split('</script>')[0].replace(/^import .*$/mg,'').replace('export default','page=');
let selected,route,toast;
const ctx={uni:{switchTab:o=>route=o.url,reLaunch:o=>route=o.url,navigateTo:o=>route=o.url,showToast:o=>toast=o.title},request:async({url})=>({data:url==='/user/shops'?[{id:2,name:'B'},{id:1,name:'A'}]:[{id:3,shopId:1,title:'广告'}]})};
vm.createContext(ctx);vm.runInContext(source,ctx);const page={...ctx.page.data(),...ctx.page.methods,$store:{commit:(_,s)=>selected=s},$set:(o,k,v)=>o[k]=v};
(async()=>{await page.load();assert.equal(page.shops[0].id,2);assert.equal(page.banners.length,1);page.openBanner(page.banners[0]);assert.equal(selected.id,1);assert.equal(route,'/pages/index/index');page.openBanner({shopId:99});assert.match(toast,/下架/);page.profile();assert.equal(route,'/pages/my/my');page.bannerError({id:3});assert.equal(page.banners.length,0);console.log('PASS directory order, banner navigation, deleted target, profile entry and image failure');})().catch(e=>{console.error(e);process.exitCode=1});
