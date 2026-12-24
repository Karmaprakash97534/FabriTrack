const api='/api/erp';let csrf='';
const $=id=>document.getElementById(id);
const esc=v=>String(v??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
async function token(){const r=await fetch('/csrf',{credentials:'same-origin'});if(r.ok)csrf=(await r.json()).token||''}
async function call(path,opts={}){const method=(opts.method||'GET').toUpperCase();if(!['GET','HEAD','OPTIONS'].includes(method)&&!csrf)await token();const headers={'Content-Type':'application/json',...(opts.headers||{})};if(!['GET','HEAD','OPTIONS'].includes(method))headers['X-XSRF-TOKEN']=csrf;const r=await fetch(api+path,{...opts,headers,credentials:'same-origin'});if(!r.ok){let m='Request failed ('+r.status+')';try{const d=await r.json();m=d.message||d.error||m}catch{}throw Error(m)}return r.status===204?null:r.json()}
function msg(id,text,ok=true){$(id).textContent=text;$(id).style.color=ok?'#16825c':'#c43d3d'}
function data(form){const x=Object.fromEntries(new FormData(form));for(const k of ['openingStock','reorderLevel','unitCost','quantity','estimatedCost','plannedQuantity','assignedWorkerId','productionOrderId'])if(x[k]!==undefined&&x[k]!=='')x[k]=Number(x[k]);if(x.assignedWorkerId==='')delete x.assignedWorkerId;return x}
function table(rows,cols){if(!rows.length)return '<p class="muted">No records yet.</p>';return '<div style="overflow:auto"><table class="erp-table"><thead><tr>'+cols.map(c=>'<th>'+c[0]+'</th>').join('')+'</tr></thead><tbody>'+rows.map(r=>'<tr>'+cols.map(c=>'<td>'+esc(c[1](r))+'</td>').join('')+'</tr>').join('')+'</tbody></table></div>'}
let materials=[],orders=[];
async function refresh(){try{const [s,m,sup,o,j]=await Promise.all([call('/summary'),call('/materials'),call('/suppliers'),call('/production-orders'),call('/job-cards')]);materials=m;suppliers=sup;orders=o;$('kMaterials').textContent=s.materials;$('kLowStock').textContent=s.lowStockItems;$('kSuppliers').textContent=s.suppliers;$('kOpenOrders').textContent=s.openOrders;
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
$('movementForm').addEventListener('submit',async e=>{e.preventDefault();const f=e.currentTarget,x=data(f),id=x.materialId;delete x.materialId;try{await call('/materials/'+id+'/movements',{method:'POST',body:JSON.stringify(x)});f.reset();msg('movementMsg','Stock movement recorded.');await refresh()}catch(err){msg('movementMsg',err.message,false)}});
$('erpRefresh').addEventListener('click',refresh);
let suppliers=[],purchaseOrders=[],bomLines=[];
function fillSelect(id,rows,label,keep=true){const el=$(id),old=keep?el.value:'';el.replaceChildren(new Option('Select',''));rows.forEach(x=>el.add(new Option(label(x),x.id)));if(old)el.value=old}
function refreshPurchasingSelects(){
 fillSelect('poSupplier',suppliers,x=>x.name);
 fillSelect('poMaterial',materials,x=>x.sku+' · '+x.name);
 fillSelect('bomMaterial',materials,x=>x.sku+' · '+x.name);
 const open=purchaseOrders.filter(x=>!['CANCELLED','RECEIVED'].includes(x.status));
 fillSelect('receiptOrder',open,x=>x.poNumber+' · '+x.status);
 fillSelect('paymentOrder',purchaseOrders.filter(x=>x.status!=='CANCELLED'&&Number(x.outstandingAmount)>0),x=>x.poNumber+' · Due ₹'+x.outstandingAmount);
}
async function refreshPurchasing(){
 try{
  const [po,bom]=await Promise.all([call('/purchase-orders'),call('/bom')]);
  purchaseOrders=po;bomLines=bom;refreshPurchasingSelects();
  $('purchaseOrdersTable').innerHTML=table(po,[['PO',x=>x.poNumber],['Supplier ID',x=>x.supplierId],['Status',x=>x.status],['Total ₹',x=>x.totalAmount],['Paid ₹',x=>x.paidAmount],['Balance ₹',x=>x.outstandingAmount]]);
  $('bomTable').innerHTML=table(bom,[['Product',x=>x.productCode+' · '+x.productName],['Unit',x=>x.businessUnit],['Material ID',x=>x.materialId],['Qty / product',x=>x.quantityPerUnit+' '+x.unit]]);
  updateReceiptLines();
 }catch(e){console.error('Purchasing refresh:',e)}
}
function updateReceiptLines(){
 const order=purchaseOrders.find(x=>String(x.id)===$('receiptOrder').value);
 const el=$('receiptLine'),old=el.value;el.replaceChildren(new Option('Select PO line',''));
 if(order)(order.items||[]).filter(x=>Number(x.receivedQuantity)<Number(x.orderedQuantity)).forEach(x=>{const m=materials.find(y=>y.id===x.materialId);el.add(new Option((m?m.sku+' · '+m.name:'Material #'+x.materialId)+' · remaining '+(Number(x.orderedQuantity)-Number(x.receivedQuantity)),x.id))});
 if(old)el.value=old;
}
$('receiptOrder').addEventListener('change',updateReceiptLines);
$('purchaseOrderForm').addEventListener('submit',async e=>{
 e.preventDefault();const f=e.currentTarget,x=Object.fromEntries(new FormData(f));
 const payload={supplierId:Number(x.supplierId),expectedDate:x.expectedDate||null,notes:x.notes||null,items:[{materialId:Number(x.materialId),quantity:Number(x.quantity),unitCost:Number(x.unitCost)}]};
 try{await call('/purchase-orders',{method:'POST',body:JSON.stringify(payload)});f.reset();msg('purchaseOrderMsg','Purchase order created.');await refresh();await refreshPurchasing()}catch(err){msg('purchaseOrderMsg',err.message,false)}
});
$('goodsReceiptForm').addEventListener('submit',async e=>{
 e.preventDefault();const f=e.currentTarget,x=Object.fromEntries(new FormData(f));
 try{await call('/purchase-orders/'+$('receiptOrder').value+'/receive',{method:'POST',body:JSON.stringify({lineId:Number(x.lineId),quantity:Number(x.quantity)})});f.reset();msg('goodsReceiptMsg','Goods receipt recorded and stock updated.');await refresh();await refreshPurchasing()}catch(err){msg('goodsReceiptMsg',err.message,false)}
});
$('supplierPaymentForm').addEventListener('submit',async e=>{
 e.preventDefault();const f=e.currentTarget,x=Object.fromEntries(new FormData(f)),id=x.purchaseOrderId;delete x.purchaseOrderId;
 const payload={amount:Number(x.amount),paymentMethod:x.paymentMethod,paymentDate:x.paymentDate||null,reference:x.reference||null};
 try{await call('/purchase-orders/'+id+'/payments',{method:'POST',body:JSON.stringify(payload)});f.reset();msg('supplierPaymentMsg','Supplier payment recorded.');await refreshPurchasing()}catch(err){msg('supplierPaymentMsg',err.message,false)}
});
$('bomForm').addEventListener('submit',async e=>{
 e.preventDefault();const f=e.currentTarget,x=Object.fromEntries(new FormData(f));x.materialId=Number(x.materialId);x.quantityPerUnit=Number(x.quantityPerUnit);
 try{await call('/bom',{method:'POST',body:JSON.stringify(x)});f.reset();msg('bomMsg','BOM line saved.');await refreshPurchasing()}catch(err){msg('bomMsg',err.message,false)}
});
$('mrpForm').addEventListener('submit',async e=>{
 e.preventDefault();const x=Object.fromEntries(new FormData(e.currentTarget));
 try{const r=await call('/material-requirements/calculate',{method:'POST',body:JSON.stringify({productCode:x.productCode,quantity:Number(x.quantity)})});
 $('mrpResult').innerHTML='<h3>'+esc(r.productCode)+' · '+esc(r.productName)+'</h3><p>Production qty: '+esc(r.productionQuantity)+' · Estimated material cost: ₹'+esc(r.estimatedMaterialCost)+'</p><p class="erp-status">'+(r.allMaterialsAvailable?'All materials available':'Material shortage detected')+'</p>'+table(r.requirements||[],[['Material',x=>x.sku+' · '+x.materialName],['Required',x=>x.requiredQuantity+' '+x.unit],['Available',x=>x.availableStock],['Shortage',x=>x.shortageQuantity],['Cost ₹',x=>x.estimatedCost],['Stock',x=>x.sufficientStock?'Available':'Shortage']]);
 msg('mrpMsg','Material requirement calculation complete.');}catch(err){$('mrpResult').innerHTML='';msg('mrpMsg',err.message,false)}
});

async function refreshAll(){await refresh()}
$('erpRefresh').removeEventListener('click',refresh);$('erpRefresh').addEventListener('click',refreshAll);
const originalRefresh=refresh;refresh=async function(){await originalRefresh();await refreshPurchasing()};

let workers=[];
function refreshProductionSelectors(){
 const active=orders.filter(x=>!['COMPLETED','CANCELLED'].includes(x.status));
 const label=x=>x.orderNumber+' · '+x.productName+' ('+x.status+')';
 ['cuttingOrder','qualityOrder','attendanceOrder','finishedGoodsOrder'].forEach(id=>{
  const el=$(id),old=el.value,optional=id==='attendanceOrder';
  el.replaceChildren(new Option(optional?'Not linked':'Select order',''));
  active.forEach(x=>el.add(new Option(label(x),x.id)));
  if(old)el.value=old;
 });
 fillSelect('attendanceWorker',workers,x=>x.fullName+' · '+(x.trade||'Worker'));
 fillSelect('cuttingMaterial',materials,x=>x.sku+' · '+x.name);
}
async function refreshManufacturingExtras(){
 try{
  const [fg,wr]=await Promise.all([call('/finished-goods'),fetch('/api/workers',{credentials:'same-origin'})]);
  if(!wr.ok)throw Error('Unable to load workers ('+wr.status+')');workers=await wr.json();refreshProductionSelectors();
  $('finishedGoodsTable').innerHTML=table(fg,[['Product code',x=>x.productCode],['Product',x=>x.productName],['Business unit',x=>x.businessUnit],['Available quantity',x=>x.quantity+' '+x.unit]]);
 }catch(e){console.error('Manufacturing extras refresh:',e)}
}
$('cuttingForm').addEventListener('submit',async e=>{
 e.preventDefault();const f=e.currentTarget,x=Object.fromEntries(new FormData(f)),id=x.orderId;delete x.orderId;
 x.materialId=Number(x.materialId);x.inputQuantity=Number(x.inputQuantity);x.usableQuantity=Number(x.usableQuantity);
 try{await call('/production-orders/'+id+'/cutting-records',{method:'POST',body:JSON.stringify(x)});f.reset();msg('cuttingMsg','Cutting record saved; input stock issued.');await refresh();await refreshManufacturingExtras();}catch(err){msg('cuttingMsg',err.message,false)}
});
$('cuttingOrder').addEventListener('change',async e=>{
 const id=e.target.value;if(!id){$('cuttingTable').innerHTML='';return}
 try{const rows=await call('/production-orders/'+id+'/cutting-records');$('cuttingTable').innerHTML=table(rows,[['Material ID',x=>x.materialId],['Input',x=>x.inputQuantity+' '+x.unit],['Usable',x=>x.usableQuantity],['Wastage',x=>x.wastageQuantity],['Date',x=>x.createdAt]])}catch(err){$('cuttingTable').textContent=err.message}
});
$('qualityForm').addEventListener('submit',async e=>{
 e.preventDefault();const f=e.currentTarget,x=Object.fromEntries(new FormData(f)),id=x.orderId;delete x.orderId;
 for(const k of ['inspectedQuantity','acceptedQuantity','rejectedQuantity'])x[k]=Number(x[k]);
 try{await call('/production-orders/'+id+'/quality-inspections',{method:'POST',body:JSON.stringify(x)});f.reset();msg('qualityMsg','Quality inspection recorded.');const rows=await call('/production-orders/'+id+'/quality-inspections');$('qualityTable').innerHTML=table(rows,[['Inspection',x=>x.inspectionNumber],['Date',x=>x.inspectionDate],['Inspected',x=>x.inspectedQuantity],['Accepted',x=>x.acceptedQuantity],['Rejected',x=>x.rejectedQuantity],['Outcome',x=>x.outcome]])}catch(err){msg('qualityMsg',err.message,false)}
});
$('qualityOrder').addEventListener('change',async e=>{
 const id=e.target.value;if(!id){$('qualityTable').innerHTML='';return}
 try{const rows=await call('/production-orders/'+id+'/quality-inspections');$('qualityTable').innerHTML=table(rows,[['Inspection',x=>x.inspectionNumber],['Date',x=>x.inspectionDate],['Inspected',x=>x.inspectedQuantity],['Accepted',x=>x.acceptedQuantity],['Rejected',x=>x.rejectedQuantity],['Outcome',x=>x.outcome]])}catch(err){$('qualityTable').textContent=err.message}
});
$('attendanceForm').addEventListener('submit',async e=>{
 e.preventDefault();const f=e.currentTarget,x=Object.fromEntries(new FormData(f));
 x.workerId=Number(x.workerId);x.productionOrderId=x.productionOrderId?Number(x.productionOrderId):null;x.dailyWage=Number(x.dailyWage);
 try{await call('/attendance',{method:'POST',body:JSON.stringify(x)});msg('attendanceMsg','Attendance saved.');f.reset();}catch(err){msg('attendanceMsg',err.message,false)}
});
$('attendanceDateForm').addEventListener('submit',async e=>{
 e.preventDefault();const date=new FormData(e.currentTarget).get('date');
 try{const rows=await call('/attendance/date/'+date);$('attendanceTable').innerHTML=table(rows,[['Worker ID',x=>x.workerId],['Status',x=>x.status],['Daily wage ₹',x=>x.dailyWage],['Earned ₹',x=>x.earnedWage],['Production order',x=>x.productionOrderId],['Notes',x=>x.notes]])}catch(err){$('attendanceTable').textContent=err.message}
});
$('payrollForm').addEventListener('submit',async e=>{
 e.preventDefault();const x=Object.fromEntries(new FormData(e.currentTarget));
 try{const r=await call('/attendance/payroll-summary?from='+encodeURIComponent(x.from)+'&to='+encodeURIComponent(x.to));
 $('payrollResult').innerHTML='<p>Attendance entries: <b>'+esc(r.attendanceEntries)+'</b></p><p>Present: '+esc(r.presentEntries)+' · Half day: '+esc(r.halfDayEntries)+' · Absent: '+esc(r.absentEntries)+'</p><p>Total earned wages: <b>₹'+esc(r.totalEarnedWages)+'</b></p>'}catch(err){$('payrollResult').textContent=err.message}
});
$('finishedGoodsForm').addEventListener('submit',async e=>{
 e.preventDefault();const f=e.currentTarget,x=Object.fromEntries(new FormData(f)),id=x.orderId;delete x.orderId;x.quantity=Number(x.quantity);
 try{await call('/production-orders/'+id+'/finished-goods',{method:'POST',body:JSON.stringify(x)});f.reset();msg('finishedGoodsMsg','Finished goods received into inventory.');await refreshManufacturingExtras()}catch(err){msg('finishedGoodsMsg',err.message,false)}
});

const baseRefresh=refresh;refresh=async function(){await baseRefresh();await refreshManufacturingExtras()};
token().then(refreshAll);