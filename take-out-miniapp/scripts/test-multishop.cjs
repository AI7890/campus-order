const fs=require('fs'),vm=require('vm'),assert=require('assert/strict');
const read=p=>fs.readFileSync(__dirname+'/../'+p,'utf8').replace(/^import .*$/mg,'');
const ctx={Vue:{use(){}},Vuex:{Store:class{constructor(c){Object.assign(this,c)}}}};
vm.createContext(ctx);vm.runInContext(read('store/index.js').replace('export default store','globalStore=store'),ctx);
const store=ctx.globalStore;store.commit=(key,value)=>store.mutations[key](store.state,value);
Object.assign(store.state,{token:'test',userId:'1',orderListData:[{id:2}],remarkData:'旧店备注'});
store.commit('selectShop',{id:'7',name:'店A',address:'地址A'});
assert.equal(store.state.token,'test');assert.equal(store.state.selectedShop.id,'7');assert.equal(store.state.orderListData.length,0);assert.equal(store.state.remarkData,'');
let requestOptions,redirect='';
const r={store,baseUrl:'http://local',releaseConfigError:()=>'',setTimeout,clearTimeout,requireLogin:()=>!!store.state.token,logout:()=>store.commit('resetSession'),uni:{switchTab(o){redirect=o.url},request(o){requestOptions=o;return {abort(){}}},reLaunch(o){redirect=o.url}}};
vm.createContext(r);vm.runInContext(read('utils/request.js').replace('export function','function'),r);
(async()=>{
 const old=r.request({url:'/user/dish/list'});assert.equal(requestOptions.header['X-Shop-Id'],'7');
 store.commit('selectShop',{id:'8',name:'店B',address:'地址B'});requestOptions.success({statusCode:200,data:{code:1,data:[{id:99}]}});await assert.rejects(old,e=>e.msg==='店铺已切换');
 store.state.selectedShop=null;await assert.rejects(r.request({url:'/user/dish/list'}));assert.equal(redirect,'/pages/shops/index');
 const directory=r.request({url:'/user/shops'});requestOptions.success({statusCode:200,data:{code:1,data:[]}});await directory;
 console.log('PASS: store switch clears local cart, preserves login, sends shop header, rejects stale results, and guards unselected access');
})().catch(e=>{console.error(e);process.exitCode=1});
