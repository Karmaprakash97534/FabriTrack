const api='/api/erp';let csrf='';
const $=id=>document.getElementById(id);
const esc=v=>String(v??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
async function token(){const r=await fetch('/csrf',{credentials:'same-origin'});if(r.ok)csrf=(await r.json()).token||''}
async function call(path,opts={}){const method=(opts.method||'GET').toUpperCase();if(!['GET','HEAD','OPTIONS'].includes(method)&&!csrf)await token();const headers={'Content-Type':'application/json',...(opts.headers||{})};if(!['GET','HEAD','OPTIONS'].includes(method))headers['X-XSRF-TOKEN']=csrf;const r=await fetch(api+path,{...opts,headers,credentials:'same-origin'});if(!r.ok){let m='Request failed ('+r.status+')';try{const d=await r.json();m=d.message||d.error||m}catch{}throw Error(m)}return r.status===204?null:r.json()}
function msg(id,text,ok=true){$(id).textContent=text;$(id).style.color=ok?'#16825c':'#c43d3d'}
function data(form){const x=Object.fromEntries(new FormData(form));for(const k of ['openingStock','reorderLevel','unitCost','quantity','estimatedCost','plannedQuantity','assignedWorkerId','productionOrderId'])if(x[k]!==undefined&&x[k]!=='')x[k]=Number(x[k]);if(x.assignedWorkerId==='')delete x.assignedWorkerId;return x}
function table(rows,cols){if(!rows.length)return '<p class="muted">No records yet.</p>';return '<div style="overflow:auto"><table class="erp-table"><thead><tr>'+cols.map(c=>'<th>'+c[0]+'</th>').join('')+'</tr></thead><tbody>'+rows.map(r=>'<tr>'+cols.map(c=>'<td>'+esc(c[1](r))+'</td>').join('')+'</tr>').join('')+'</tbody></table></div>'}
let materials=[],orders=[];
async function refresh(){try{const [s,m,sup,o,j]=await Promise.all([call('/summary'),call('/materials'),call('/suppliers'),call('/production-orders'),call('/job-cards')]);materials=m;orders=o;$('kMaterials').textContent=s.materials;$('kLowStock').textContent=s.lowStockItems;$('kSuppliers').textContent=s.suppliers;$('kOpenOrders').textContent=s.openOrders;
$('materialsTable').innerHTML=table(m,[['SKU',x=>x.sku],['Material',x=>x.name],['Business unit',x=>x.businessUnit],['Current stock',x=>x.currentStock+' '+x.unit],['Reorder level',x=>x.reorderLevel],['Status',x=>x.lowStock?'LOW STOCK':'OK']]);
$('suppliersTable').innerHTML=table(sup,[['Supplier',x=>x.name],['Type',x=>x.supplierType],['Phone',x=>x.phone],['GSTIN',x=>x.gstin]]);
$('ordersTable').innerHTML=table(o,[['Order',x=>x.orderNumber],['Product',x=>x.productName],['Customer',x=>x.customerName],['Qty',x=>x.quantity+' '+x.unit],['Target',x=>x.targetDate],['Status',x=>x.status]]);
$('jobsTable').innerHTML=table(j,[['Order ID',x=>x.productionOrderId],['Stage',x=>x.stage],['Planned',x=>x.plannedQuantity],['Completed',x=>x.completedQuantity],['Status',x=>x.status]]);
const ms=$('movementMaterial'),mv=ms.value;ms.replaceChildren(new Option('Select material',''));m.forEach(x=>ms.add(new Option(x.sku+' · '+x.name+' ('+x.currentStock+' '+x.unit+')',x.id)));ms.value=mv;
const jo=$('jobOrder'),ov=jo.value;jo.replaceChildren(new Option('Select order',''));o.forEach(x=>jo.add(new Option(x.orderNumber+' · '+x.productName,x.id)));jo.value=ov;
}catch(e){if(e.message.includes('401')||e.message.includes('403'))location.href='/login.html';else console.error(e)}}
async function submit(id,path,success){$(id).addEventListener('submit',async e=>{e.preventDefault();const f=e.currentTarget;try{await call(path,{method:'POST',body:JSON.stringify(data(f))});f.reset();msg(id.replace('Form','Msg'),success);await refresh()}catch(err){msg(id.replace('Form','Msg'),err.message,false)}})}
submit('materialForm','/materials','Material saved.');
submit('supplierForm','/suppliers','Supplier saved.');
submit('orderForm','/production-orders','Production order created.');
submit('jobForm','/job-cards','Job card created.');
submit('movementForm','/materials/0/movements','Stock movement saved.');
$('movementForm').addEventListener('submit',async e=>{e.preventDefault();const f=e.currentTarget,x=data(f),id=x.materialId;delete x.materialId;try{await call('/materials/'+id+'/movements',{method:'POST',body:JSON.stringify(x)});f.reset();msg('movementMsg','Stock movement recorded.');await refresh()}catch(err){msg('movementMsg',err.message,false)}});
$('erpRefresh').addEventListener('click',refresh);token().then(refresh);