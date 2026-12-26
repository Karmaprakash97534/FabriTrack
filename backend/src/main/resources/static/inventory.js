(()=>{
'use strict';
const root='/api/inventory';
let csrf='';
const $=id=>document.getElementById(id);
const esc=value=>String(value??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
async function token(){const r=await fetch('/csrf',{credentials:'same-origin'});if(!r.ok)throw new Error('Secure session unavailable. Refresh and sign in again.');const d=await r.json();csrf=d.token||''}
async function api(path,options={}){const method=(options.method||'GET').toUpperCase();const headers={...(options.headers||{})};if(!['GET','HEAD','OPTIONS'].includes(method)){if(!csrf)await token();headers['Content-Type']='application/json';headers['X-XSRF-TOKEN']=csrf}const r=await fetch(root+path,{...options,headers,credentials:'same-origin'});if(!r.ok){let message='Request failed ('+r.status+')';try{const d=await r.json();message=d.message||d.error||message}catch{}throw new Error(message)}return r.status===204?null:r.json()}
function message(id,text,ok=true){const el=$(id);if(el){el.textContent=text;el.style.color=ok?'#16825c':'#c43d3d'}}
function values(form){const d=Object.fromEntries(new FormData(form).entries());for(const k of ['reorderLevel','materialId','warehouseId','quantity'])if(d[k]!==undefined)d[k]=Number(d[k]);return d}
async function load(){try{const [materials,warehouses,stock,movements]=await Promise.all([api('/materials'),api('/warehouses'),api('/stock'),api('/movements')]);$('invMaterialCount').textContent=materials.length;$('invWarehouseCount').textContent=warehouses.length;$('invLowCount').textContent=stock.filter(x=>x.lowStock).length;
const fill=(id,items,label)=>{const s=$(id),old=s.value;s.replaceChildren(new Option('Select '+label,''));items.forEach(x=>s.add(new Option(x.name+' · '+(x.sku||x.code),String(x.id))));s.value=old};
fill('invMaterialSelect',materials,'material');fill('invWarehouseSelect',warehouses,'warehouse');
$('inventoryStockRows').innerHTML=stock.length?stock.map(x=>'<tr><td>'+esc(x.sku)+'</td><td>'+esc(x.materialName)+'</td><td>'+esc(x.warehouse)+'</td><td>'+esc(x.quantity)+' '+esc(x.unit)+'</td><td>'+esc(x.reorderLevel)+'</td><td><span class="'+(x.lowStock?'stock-low':'stock-ok')+'">'+(x.lowStock?'Low stock':'In stock')+'</span></td></tr>').join(''):'<tr><td colspan="6">Add materials and warehouses to begin.</td></tr>';
$('inventoryMovementRows').innerHTML=movements.length?movements.map(x=>'<tr><td>'+esc(String(x.createdAt||'').replace('T',' ').slice(0,19))+'</td><td>'+esc(x.materialId)+'</td><td>'+esc(x.warehouseId)+'</td><td>'+esc(x.movementType)+'</td><td>'+esc(x.quantity)+'</td><td>'+esc(x.reference||'—')+'</td></tr>').join(''):'<tr><td colspan="6">No stock movements recorded yet.</td></tr>';
}catch(e){message('movementMsg',e.message,false);if(/401|403/.test(e.message))location.href='/login.html'}}
$('materialForm').addEventListener('submit',async e=>{e.preventDefault();const f=e.currentTarget;try{await api('/materials',{method:'POST',body:JSON.stringify(values(f))});f.reset();message('materialMsg','Material saved.');await load()}catch(err){message('materialMsg',err.message,false)}});
$('warehouseForm').addEventListener('submit',async e=>{e.preventDefault();const f=e.currentTarget;try{await api('/warehouses',{method:'POST',body:JSON.stringify(values(f))});f.reset();message('warehouseMsg','Warehouse saved.');await load()}catch(err){message('warehouseMsg',err.message,false)}});
$('movementForm').addEventListener('submit',async e=>{e.preventDefault();const f=e.currentTarget;try{await api('/movements',{method:'POST',body:JSON.stringify(values(f))});f.reset();message('movementMsg','Stock movement saved successfully.');await load()}catch(err){message('movementMsg',err.message,false)}});
$('inventoryRefresh').addEventListener('click',load);
token().then(load).catch(e=>message('movementMsg',e.message,false));
})();