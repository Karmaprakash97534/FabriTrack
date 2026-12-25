const api='/api/erp';let csrf='';let erpSession=null;
const $=id=>document.getElementById(id);
const esc=v=>String(v??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
async function token(){const r=await fetch('/csrf',{credentials:'same-origin'});if(r.ok)csrf=(await r.json()).token||''}
function hasRole(...names){return !!erpSession&&(erpSession.roles||[]).some(role=>names.includes(role.replace(/^ROLE_/,'')));}
function showForRoles(element,roles){if(element)element.hidden=!hasRole(...roles);}
async function loadRoleContext(){try{erpSession=await call('/session');const roles=(erpSession.roles||[]).map(x=>x.replace(/^ROLE_/,''));const roleNames={ADMIN:'Administrator',STOREKEEPER:'Storekeeper',PRODUCTION_MANAGER:'Production Manager',ACCOUNTANT:'Accountant'};const label=roles.map(x=>roleNames[x]||x).join(', ')||'ERP user';$('erpRoleStatus').textContent=esc(erpSession.username)+' · '+label;$('erpRoleStatus').setAttribute('aria-label','Signed in as '+erpSession.username+', role '+label);document.body.dataset.erpRole=roles.join(' ');
 const admin=['ADMIN'];showForRoles($('erpUserManagement'),admin);const stock=['ADMIN','STOREKEEPER'],production=['ADMIN','PRODUCTION_MANAGER'],finance=['ADMIN','ACCOUNTANT'],ops=['ADMIN','STOREKEEPER','PRODUCTION_MANAGER'];
 showForRoles($('materialMaster'),ops);showForRoles($('supplierMaster'),ops);showForRoles($('productionModule'),production);showForRoles($('purchaseOrdersModule'),stock);showForRoles($('bomMrpModule'),production);showForRoles($('cuttingQcModule'),production);showForRoles($('remnantConsumption'),production);showForRoles($('workforceModule'),admin);showForRoles($('finishedGoodsModule'),production);showForRoles($('managementReports'),admin);showForRoles($('accountsModule'),finance);
 showForRoles($('erpStats'),ops.concat(['ACCOUNTANT']));
 showForRoles($('aiStockRiskPanel'),['ADMIN','STOREKEEPER','PRODUCTION_MANAGER']);
 showForRoles($('aiProductionPlannerPanel'),['ADMIN','PRODUCTION_MANAGER']);
 showForRoles($('aiCuttingPanel'),['ADMIN','PRODUCTION_MANAGER']);
 showForRoles($('movementForm')?.closest('.panel'),stock);showForRoles($('materialForm'),stock);showForRoles($('supplierForm'),admin);showForRoles($('supplierPaymentForm'),finance);showForRoles($('dispatchForm'),production);showForRoles($('dispatchTable'),['ADMIN','PRODUCTION_MANAGER','ACCOUNTANT']);
 showForRoles($('invoiceForm'),finance);showForRoles($('invoicePaymentForm'),finance);showForRoles($('invoiceTable'),finance);showForRoles($('printInvoiceSelect')?.closest('div'),finance);
 }catch(e){$('erpRoleStatus').textContent='Unable to verify ERP role';throw e;}}
async function call(path,opts={}){const method=(opts.method||'GET').toUpperCase();if(!['GET','HEAD','OPTIONS'].includes(method)&&!csrf)await token();const headers={'Content-Type':'application/json',...(opts.headers||{})};if(!['GET','HEAD','OPTIONS'].includes(method))headers['X-XSRF-TOKEN']=csrf;const r=await fetch(api+path,{...opts,headers,credentials:'same-origin'});if(!r.ok){let m='Request failed ('+r.status+')';try{const d=await r.json();m=d.message||d.error||m}catch{}throw Error(m)}return r.status===204?null:r.json()}
function msg(id,text,ok=true){$(id).textContent=text;$(id).style.color=ok?'#16825c':'#c43d3d'}
function data(form){const x=Object.fromEntries(new FormData(form));for(const k of ['openingStock','reorderLevel','unitCost','quantity','estimatedCost','plannedQuantity','assignedWorkerId','productionOrderId'])if(x[k]!==undefined&&x[k]!=='')x[k]=Number(x[k]);if(x.assignedWorkerId==='')delete x.assignedWorkerId;return x}
function table(rows,cols){if(!rows.length)return '<p class="muted">No records yet.</p>';return '<div style="overflow:auto"><table class="erp-table"><thead><tr>'+cols.map(c=>'<th>'+c[0]+'</th>').join('')+'</tr></thead><tbody>'+rows.map(r=>'<tr>'+cols.map(c=>'<td>'+esc(c[1](r))+'</td>').join('')+'</tr>').join('')+'</tbody></table></div>'}
let materials=[],orders=[];
async function refresh(){try{const admin=hasRole('ADMIN'),stock=hasRole('STOREKEEPER'),production=hasRole('PRODUCTION_MANAGER');const [s,m,sup,o,j]=await Promise.all([call('/summary'),(admin||stock||production)?call('/materials'):Promise.resolve([]),(admin||stock||production)?call('/suppliers'):Promise.resolve([]),(admin||production)?call('/production-orders'):Promise.resolve([]),(admin||production)?call('/job-cards'):Promise.resolve([])]);materials=m;suppliers=sup;orders=o;fillSelect('dispatchOrder',o.filter(x=>x.status==='COMPLETED'),x=>x.orderNumber+' · '+x.productName);$('kMaterials').textContent=s.materials;$('kLowStock').textContent=s.lowStockItems;$('kSuppliers').textContent=s.suppliers;$('kOpenOrders').textContent=s.openOrders;
$('materialsTable').innerHTML=table(m,[['SKU',x=>x.sku],['Material',x=>x.name],['Business unit',x=>x.businessUnit],['Current stock',x=>x.currentStock+' '+x.unit],['Reorder level',x=>x.reorderLevel],['Status',x=>x.lowStock?'LOW STOCK':'OK']]);
$('suppliersTable').innerHTML=table(sup,[['Supplier',x=>x.name],['Type',x=>x.supplierType],['Phone',x=>x.phone],['GSTIN',x=>x.gstin]]);
$('ordersTable').innerHTML=table(o,[['Order',x=>x.orderNumber],['Product',x=>x.productName],['Customer',x=>x.customerName],['Qty',x=>x.quantity+' '+x.unit],['Target',x=>x.targetDate],['Status',x=>x.status]]);
$('jobsTable').innerHTML=table(j,[['Order ID',x=>x.productionOrderId],['Stage',x=>x.stage],['Planned',x=>x.plannedQuantity],['Completed',x=>x.completedQuantity],['Status',x=>x.status]]);
const ms=$('movementMaterial'),mv=ms.value;ms.replaceChildren(new Option('Select material',''));m.forEach(x=>ms.add(new Option(x.sku+' · '+x.name+' ('+x.currentStock+' '+x.unit+')',x.id)));ms.value=mv;
fillSelect('remnantMaterial',m,x=>x.sku+' · '+x.name);await refreshRemnants();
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
  const [po,bom]=await Promise.all([hasRole('ADMIN','STOREKEEPER')?call('/purchase-orders'):Promise.resolve([]),hasRole('ADMIN','PRODUCTION_MANAGER')?call('/bom'):Promise.resolve([])]);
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
 if(!hasRole('ADMIN','PRODUCTION_MANAGER'))return;
 try{
  const fg=await call('/finished-goods');
  if(hasRole('ADMIN')){const wr=await fetch('/api/workers',{credentials:'same-origin'});if(!wr.ok)throw Error('Unable to load workers ('+wr.status+')');workers=await wr.json();}else{workers=[];}refreshProductionSelectors();
  $('finishedGoodsTable').innerHTML=table(fg,[['Product code',x=>x.productCode],['Product',x=>x.productName],['Business unit',x=>x.businessUnit],['Available quantity',x=>x.quantity+' '+x.unit]]);
 }catch(e){console.error('Manufacturing extras refresh:',e)}
}
async function refreshRemnants(){
 if(!hasRole('ADMIN','STOREKEEPER','PRODUCTION_MANAGER'))return;
 try{
  const rows=await call('/remnants');
  $('remnantsTable').innerHTML=table(rows,[['Reference',x=>x.reference],['Material',x=>x.materialSku+' · '+x.materialName],['Remaining',x=>x.quantity+' '+x.unit],['Location',x=>x.location||'—'],['Status',x=>x.status],['Registered',x=>x.createdAt]]);
  const rem=$('consumeRemnant'),old=rem.value;rem.replaceChildren(new Option('Select remnant',''));
  rows.filter(x=>x.status==='AVAILABLE'&&Number(x.quantity)>0).forEach(x=>rem.add(new Option(x.reference+' · '+x.materialSku+' · '+x.quantity+' '+x.unit,x.id)));
  rem.value=old;
  const ord=$('consumeOrder'),oldOrder=ord.value;ord.replaceChildren(new Option('Select order',''));
  orders.filter(x=>['PLANNED','IN_PROGRESS'].includes(x.status)).forEach(x=>ord.add(new Option(x.orderNumber+' · '+x.productName,x.id)));
  ord.value=oldOrder;
 }catch(err){$('remnantsTable').textContent='Unable to load remnant register: '+err.message;}
}
$('remnantMaterial').addEventListener('change',e=>{
 const m=materials.find(x=>String(x.id)===e.target.value);$('remnantUnit').value=m?m.unit:'';
});
$('remnantForm').addEventListener('submit',async e=>{
 e.preventDefault();const f=e.currentTarget,x=Object.fromEntries(new FormData(f));
 x.materialId=Number(x.materialId);x.quantity=Number(x.quantity);
 try{await call('/remnants',{method:'POST',body:JSON.stringify(x)});f.reset();$('remnantUnit').value='';msg('remnantMsg','Remnant registered for reuse. Stock quantity was not changed.');await refreshRemnants();}
 catch(err){msg('remnantMsg',err.message,false);}
});
$('consumeRemnant').addEventListener('change',async e=>{
 const id=e.target.value;if(!id){$('remnantMovements').innerHTML='';return;}
 try{const rows=await call('/remnants/'+id+'/movements');$('remnantMovements').innerHTML=table(rows,[['Production order',x=>x.productionOrderNumber],['Used quantity',x=>x.quantity],['Balance after',x=>x.balanceAfter],['Reason',x=>x.reason||'—'],['Date',x=>x.createdAt]]);}catch(err){$('remnantMovements').textContent=err.message;}
});
$('remnantConsumeForm').addEventListener('submit',async e=>{
 e.preventDefault();const f=e.currentTarget,x=Object.fromEntries(new FormData(f)),id=x.remnantId;delete x.remnantId;
 x.productionOrderId=Number(x.productionOrderId);x.quantity=Number(x.quantity);
 try{await call('/remnants/'+id+'/consume',{method:'POST',body:JSON.stringify(x)});f.reset();msg('remnantConsumeMsg','Consumption recorded. Remnant balance updated; raw material stock was not deducted again.');await refresh();await refreshRemnants();}catch(err){msg('remnantConsumeMsg',err.message,false);}
});
$('cuttingForm').addEventListener('submit',async e=>{
 e.preventDefault();const f=e.currentTarget,x=Object.fromEntries(new FormData(f)),id=x.orderId;delete x.orderId;
 x.materialId=Number(x.materialId);x.inputQuantity=Number(x.inputQuantity);x.usableQuantity=Number(x.usableQuantity);
 try{await call('/production-orders/'+id+'/cutting-records',{method:'POST',body:JSON.stringify(x)});f.reset();msg('cuttingMsg','Cutting record saved; input stock issued.');await refresh();await refreshManufacturingExtras();}catch(err){msg('cuttingMsg',err.message,false)}
});
$('cuttingOrder').addEventListener('change',async e=>{
 const id=e.target.value;if(!id){$('cuttingTable').innerHTML='';return}
 try{const rows=await call('/production-orders/'+id+'/cutting-records');$('cuttingTable').innerHTML=table(rows,[['Material ID',x=>x.materialId],['Input',x=>x.inputQuantity+' '+x.unit],['Usable',x=>x.usableQuantity],['Wastage',x=>x.wastageQuantity],['Date',x=>x.createdAt]])}catch(err){$('cuttingTable').textContent=err.message}
});

$('qualityAiAnalyze').addEventListener('click',async()=>{
 const orderId=$('qualityOrder').value;
 if(!orderId){msg('qualityMsg','Select a production order first.',false);return}
 $('qualityAiAnalyze').disabled=true;$('qualityAiResult').textContent='Analyzing recorded inspection history…';
 try{
  const result=await call('/ai/quality-risk',{method:'POST',body:JSON.stringify({orderId:Number(orderId)})});
  $('qualityAiResult').textContent=[
   'AI QUALITY RISK REPORT',
   'Product / order: '+(result.product_code||'—'),
   'Inspected: '+(result.inspected_quantity||'—'),
   'Rejected: '+(result.rejected_quantity||'—'),
   'Rejection rate: '+(result.rejection_rate_pct||'—')+'%',
   'Trend: '+(result.trend||'—'),
   'Risk score: '+(result.risk_score||'—')+' / 100',
   'Risk level: '+(result.risk_level||'—'),
   'Recommended actions:',
   ...(result.recommended_actions||[]).map((x,i)=>(i+1)+'. '+x),
   result.note||''
  ].filter(Boolean).join('\n');
 }catch(err){$('qualityAiResult').textContent='AI analysis unavailable: '+err.message}
 finally{$('qualityAiAnalyze').disabled=false}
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

let dispatchRows=[],invoiceRows=[],expenseRows=[];
function refreshFinanceSelectors(){
 fillSelect('dispatchOrder',orders.filter(x=>x.status==='COMPLETED'),x=>x.orderNumber+' · '+x.productName);
 fillSelect('invoiceDispatch',dispatchRows,x=>x.reference+' · '+x.customerName+' · '+x.quantity+' '+x.unit);
 fillSelect('paymentInvoice',invoiceRows.filter(x=>Number(x.paidAmount)<Number(x.totalAmount)),x=>x.invoiceNumber+' · Due ₹'+(Number(x.totalAmount)-Number(x.paidAmount)).toFixed(2));
 fillSelect('printInvoiceSelect',invoiceRows,x=>x.invoiceNumber+' · '+x.customerName);
 fillSelect('expenseSelect',expenseRows.filter(x=>Number(x.paidAmount)<Number(x.amount)),x=>x.description+' · Due ₹'+(Number(x.amount)-Number(x.paidAmount)).toFixed(2));
 fillSelect('ledgerSupplier',suppliers,x=>x.name);
}
async function refreshFinance(){
 if(hasRole('PRODUCTION_MANAGER')&&!hasRole('ADMIN')){try{dispatchRows=await call('/dispatches');$('dispatchTable').innerHTML=table(dispatchRows,[['Reference',x=>x.reference],['Order ID',x=>x.productionOrderId],['Customer',x=>x.customerName],['Product',x=>x.productCode],['Qty',x=>x.quantity],['Date',x=>x.dispatchDate]]);refreshFinanceSelectors();}catch(e){console.error('Dispatch refresh:',e)}return;}
 if(!hasRole('ADMIN','ACCOUNTANT'))return;
 try{
  const [ds,ivs,exps]=await Promise.all([call('/dispatches'),call('/invoices'),call('/expenses')]);
  dispatchRows=ds;invoiceRows=ivs;expenseRows=exps;refreshFinanceSelectors();
  $('dispatchTable').innerHTML=table(ds,[['Reference',x=>x.reference],['Order ID',x=>x.productionOrderId],['Customer',x=>x.customerName],['Product',x=>x.productCode],['Qty',x=>x.quantity],['Date',x=>x.dispatchDate]]);
  $('invoiceTable').innerHTML=table(ivs,[['Invoice',x=>x.invoiceNumber],['Customer',x=>x.customerName],['Taxable ₹',x=>x.taxableAmount],['GST ₹',x=>Number(x.cgstAmount)+Number(x.sgstAmount)+Number(x.igstAmount)],['Total ₹',x=>x.totalAmount],['Paid ₹',x=>x.paidAmount],['Status',x=>x.paymentStatus]]);
  $('expenseTable').innerHTML=table(exps,[['Date',x=>x.expenseDate],['Category',x=>x.category],['Description',x=>x.description],['Amount ₹',x=>x.amount],['Paid ₹',x=>x.paidAmount],['Status',x=>x.paymentStatus]]);
 }catch(e){console.error('Finance refresh:',e)}
}
$('dispatchForm').addEventListener('submit',async e=>{
 e.preventDefault();const f=e.currentTarget,x=Object.fromEntries(new FormData(f)),id=x.orderId;delete x.orderId;x.quantity=Number(x.quantity);
 try{await call('/production-orders/'+id+'/dispatches',{method:'POST',body:JSON.stringify(x)});f.reset();msg('dispatchMsg','Dispatch recorded and finished stock reduced.');await refreshFinance();await refreshManufacturingExtras()}catch(err){msg('dispatchMsg',err.message,false)}
});
$('invoiceForm').addEventListener('submit',async e=>{
 e.preventDefault();const f=e.currentTarget,x=Object.fromEntries(new FormData(f)),id=x.dispatchId;delete x.dispatchId;
 for(const k of ['quantity','unitPrice','gstRate'])x[k]=Number(x[k]);
 try{await call('/dispatches/'+id+'/invoices',{method:'POST',body:JSON.stringify(x)});f.reset();msg('invoiceMsg','Invoice calculation and record saved.');await refreshFinance()}catch(err){msg('invoiceMsg',err.message,false)}
});
$('invoicePaymentForm').addEventListener('submit',async e=>{
 e.preventDefault();const f=e.currentTarget,x=Object.fromEntries(new FormData(f)),id=x.invoiceId;delete x.invoiceId;x.amount=Number(x.amount);
 try{await call('/invoices/'+id+'/payments',{method:'POST',body:JSON.stringify(x)});f.reset();msg('invoicePaymentMsg','Customer collection recorded.');await refreshFinance()}catch(err){msg('invoicePaymentMsg',err.message,false)}
});
$('expenseForm').addEventListener('submit',async e=>{
 e.preventDefault();const f=e.currentTarget,x=Object.fromEntries(new FormData(f));x.amount=Number(x.amount);
 try{await call('/expenses',{method:'POST',body:JSON.stringify(x)});f.reset();msg('expenseMsg','Expense recorded.');await refreshFinance()}catch(err){msg('expenseMsg',err.message,false)}
});
$('expensePaymentForm').addEventListener('submit',async e=>{
 e.preventDefault();const f=e.currentTarget,x=Object.fromEntries(new FormData(f)),id=x.expenseId;delete x.expenseId;x.amount=Number(x.amount);
 try{await call('/expenses/'+id+'/payments',{method:'POST',body:JSON.stringify(x)});f.reset();msg('expensePaymentMsg','Expense payment recorded.');await refreshFinance()}catch(err){msg('expensePaymentMsg',err.message,false)}
});
$('accountsRangeForm').addEventListener('submit',async e=>{
 e.preventDefault();const x=Object.fromEntries(new FormData(e.currentTarget)),q='?from='+encodeURIComponent(x.from)+'&to='+encodeURIComponent(x.to);
 try{const [s,cb]=await Promise.all([call('/accounts/summary'+q),call('/accounts/cash-book'+q)]);
 $('accountsSummary').innerHTML='<p>Sales (ex-GST): ₹'+esc(s.invoicedSalesExcludingGst)+' · GST charged: ₹'+esc(s.gstCharged)+' · Gross invoices: ₹'+esc(s.grossInvoiceTotal)+'</p><p>Collections: ₹'+esc(s.customerCollections)+' · Receivables: ₹'+esc(s.outstandingReceivables)+'</p><p>Expenses: ₹'+esc(s.totalExpenses)+' · Paid: ₹'+esc(s.paidExpenses)+' · Outstanding: ₹'+esc(s.outstandingExpenses)+'</p><p>Operating surplus before unrecorded costs: ₹'+esc(s.operatingSurplusBeforeUnrecordedCosts)+'</p>';
 $('cashBookTable').innerHTML='<h4>Cash Book · In ₹'+esc(cb.totalIn)+' / Out ₹'+esc(cb.totalOut)+' / Net ₹'+esc(cb.netMovement)+'</h4>'+table(cb.transactions||[],[['Date',x=>x.transactionDate],['Direction',x=>x.direction],['Party',x=>x.counterparty],['Description',x=>x.description],['Method',x=>x.paymentMethod],['Amount ₹',x=>x.amount],['Reference',x=>x.reference]])}catch(err){$('accountsSummary').textContent=err.message}
});
$('customerLedgerForm').addEventListener('submit',async e=>{
 e.preventDefault();const name=new FormData(e.currentTarget).get('customer');
 try{const r=await call('/accounts/customer-ledger?customer='+encodeURIComponent(name));$('customerLedgerResult').innerHTML='<p>Invoices: '+esc(r.invoiceCount)+' · Billed ₹'+esc(r.totalBilled)+' · Received ₹'+esc(r.totalReceived)+' · Outstanding ₹'+esc(r.outstanding)+'</p>'+table(r.invoices||[],[['Invoice',x=>x.invoiceNumber],['Date',x=>x.invoiceDate],['Total ₹',x=>x.totalAmount],['Paid ₹',x=>x.paidAmount],['Status',x=>x.paymentStatus]])}catch(err){$('customerLedgerResult').textContent=err.message}
});
$('supplierLedgerForm').addEventListener('submit',async e=>{
 e.preventDefault();const id=new FormData(e.currentTarget).get('supplierId');
 try{const r=await call('/accounts/supplier-ledger?supplierId='+encodeURIComponent(id));$('supplierLedgerResult').innerHTML='<p>'+esc(r.supplierName)+' · Orders '+esc(r.purchaseOrderCount)+' · Purchases ₹'+esc(r.totalPurchases)+' · Paid ₹'+esc(r.totalPaid)+' · Outstanding ₹'+esc(r.outstanding)+'</p>'+table(r.purchaseOrders||[],[['PO',x=>x.poNumber],['Status',x=>x.status],['Total ₹',x=>x.totalAmount],['Paid ₹',x=>x.paidAmount]])}catch(err){$('supplierLedgerResult').textContent=err.message}
});

const previousRefresh=refresh;refresh=async function(){await previousRefresh();await refreshFinance()};
token().then(loadRoleContext).then(async()=>{if(hasRole('ADMIN'))await loadErpUsers();}).then(refreshAll).then(refreshManagementReport).catch(error=>{console.error('ERP initialization failed:',error);if(error.message.includes('401')||error.message.includes('403'))location.href='/login.html';});
async function refreshManagementReport(){
 if(!hasRole('ADMIN'))return;
 try{
  const [production,dispatches,finished,invoices,summary]=await Promise.all([
   call('/production-orders'),call('/dispatches'),call('/finished-goods'),call('/invoices'),call('/summary')
  ]);
  const active=production.filter(x=>!['COMPLETED','CANCELLED'].includes(x.status));
  const dispatched=dispatches.reduce((n,x)=>n+Number(x.quantity||0),0);
  const finishedQty=finished.reduce((n,x)=>n+Number(x.quantity||0),0);
  const invoiceTotal=invoices.reduce((n,x)=>n+Number(x.totalAmount||0),0);
  const cards=[
   ['Production orders',production.length],
   ['Active orders',active.length],
   ['Dispatch quantity',dispatched.toFixed(3)],
   ['Finished stock quantity',finishedQty.toFixed(3)],
   ['Invoice total (₹)',invoiceTotal.toFixed(2)]
  ];
  $('managementReportStats').innerHTML=cards.map(x=>'<article><span>'+esc(x[0])+'</span><strong>'+esc(x[1])+'</strong></article>').join('');
  const byStatus={};production.forEach(x=>byStatus[x.status]=(byStatus[x.status]||0)+1);
  const statusRows=Object.entries(byStatus).map(([status,count])=>({status,count}));
  $('managementReportDetails').innerHTML='<p>Low-stock materials: <b>'+esc(summary.lowStockItems)+'</b> · Materials tracked: <b>'+esc(summary.materials)+'</b> · Suppliers: <b>'+esc(summary.suppliers)+'</b></p><h3>Production orders by status</h3>'+table(statusRows,[['Status',x=>x.status],['Orders',x=>x.count]])+'<p class="erp-note">Dispatch quantity and finished stock are cumulative/current values from recorded movements; invoice total is the sum of saved invoice totals, not collections.</p>';
 }catch(err){$('managementReportDetails').textContent='Unable to load management report: '+err.message}
}
$('managementReportRefresh').addEventListener('click',refreshManagementReport);

function csvCell(value){const s=String(value??'');return '"'+s.replace(/"/g,'""')+'"'}
function downloadCsv(filename,rows,columns){
 const content=[columns.map(x=>csvCell(x[0])).join(','),...rows.map(row=>columns.map(x=>csvCell(x[1](row))).join(','))].join('\r\n');
 const blob=new Blob(['\uFEFF'+content],{type:'text/csv;charset=utf-8;'});
 const url=URL.createObjectURL(blob),a=document.createElement('a');a.href=url;a.download=filename;document.body.appendChild(a);a.click();a.remove();URL.revokeObjectURL(url);
}
$('printInvoiceButton').addEventListener('click',()=>{
 const invoice=invoiceRows.find(x=>String(x.id)===$('printInvoiceSelect').value);
 if(!invoice){msg('invoiceMsg','Please select an invoice to print.',false);return}
 const popup=window.open('','_blank','width=900,height=720');
 if(!popup){msg('invoiceMsg','Allow pop-ups to print the invoice.',false);return}
 const amount=(v)=>Number(v||0).toFixed(2);
 const fields=[['Invoice number',invoice.invoiceNumber],['Invoice date',invoice.invoiceDate],['Customer',invoice.customerName],['Product',invoice.productName],['Product code',invoice.productCode],['Quantity',invoice.quantity+' '+invoice.unit],['Unit price', '₹'+amount(invoice.unitPrice)],['Taxable amount','₹'+amount(invoice.taxableAmount)],['GST rate',amount(invoice.gstRate)+'%'],['CGST','₹'+amount(invoice.cgstAmount)],['SGST','₹'+amount(invoice.sgstAmount)],['IGST','₹'+amount(invoice.igstAmount)],['Invoice total','₹'+amount(invoice.totalAmount)],['Paid','₹'+amount(invoice.paidAmount)],['Balance','₹'+amount(Number(invoice.totalAmount)-Number(invoice.paidAmount))],['Payment status',invoice.paymentStatus]];
 popup.document.write('<!doctype html><html><head><meta charset="utf-8"><title>Invoice '+esc(invoice.invoiceNumber)+'</title><style>body{font:14px Arial,sans-serif;color:#182230;margin:36px}h1{margin-bottom:4px}.muted{color:#667085}table{width:100%;border-collapse:collapse;margin-top:24px}td{padding:10px;border-bottom:1px solid #ddd}td:first-child{font-weight:bold;width:38%}.total{font-size:18px;font-weight:bold}@media print{button{display:none}}</style></head><body><h1>Tax Invoice</h1><p class="muted">FabriTrack invoice record · Seller identity and statutory fields must be completed by the business before legal issue.</p><table>'+fields.map(([k,v])=>'<tr><td>'+esc(k)+'</td><td>'+esc(v)+'</td></tr>').join('')+'</table><p class="muted">'+esc(invoice.notes||'')+'</p><button onclick="window.print()">Print / Save as PDF</button></body></html>');
 popup.document.close();popup.focus();
});
$('exportProductionCsv').addEventListener('click',()=>downloadCsv('fabritrack-production-report.csv',orders,[['Order number',x=>x.orderNumber],['Product',x=>x.productName],['Customer',x=>x.customerName],['Business unit',x=>x.businessUnit],['Quantity',x=>x.quantity],['Unit',x=>x.unit],['Target date',x=>x.targetDate],['Status',x=>x.status]]));
$('exportInvoicesCsv').addEventListener('click',()=>downloadCsv('fabritrack-invoices-report.csv',invoiceRows,[['Invoice number',x=>x.invoiceNumber],['Date',x=>x.invoiceDate],['Customer',x=>x.customerName],['Product',x=>x.productName],['Taxable amount',x=>x.taxableAmount],['GST rate',x=>x.gstRate],['CGST',x=>x.cgstAmount],['SGST',x=>x.sgstAmount],['IGST',x=>x.igstAmount],['Total',x=>x.totalAmount],['Paid',x=>x.paidAmount],['Status',x=>x.paymentStatus]]));


async function loadErpUsers(){
 if(!hasRole('ADMIN'))return;
 const rows=await call('/users');
 $('erpUsersTable').innerHTML=rows.length?'<div style="overflow:auto"><table class="erp-table"><thead><tr><th>Username</th><th>Role</th><th>Enabled</th><th>New password (optional)</th><th>Action</th></tr></thead><tbody>'+rows.map(x=>'<tr><td>'+esc(x.username)+'</td><td><select data-user-role="'+x.id+'">'+['ADMIN','STOREKEEPER','PRODUCTION_MANAGER','ACCOUNTANT'].map(r=>'<option value="'+r+'"'+(r===x.role?' selected':'')+'>'+r+'</option>').join('')+'</select></td><td><input type="checkbox" data-user-enabled="'+x.id+'" '+(x.enabled?'checked':'')+'></td><td><input type="password" data-user-password="'+x.id+'" minlength="12" maxlength="72" autocomplete="new-password" placeholder="Leave blank to keep"></td><td><button type="button" data-save-user="'+x.id+'">Save</button></td></tr>').join('')+'</tbody></table></div>':'<p class="muted">No ERP users found.</p>';
}
$('erpUserCreateForm').addEventListener('submit',async e=>{
 e.preventDefault();const form=e.currentTarget;const payload=Object.fromEntries(new FormData(form));
 try{await call('/users',{method:'POST',body:JSON.stringify(payload)});form.reset();msg('erpUserCreateMsg','ERP user created successfully.');await loadErpUsers();}
 catch(err){msg('erpUserCreateMsg',err.message,false);}
});
$('erpUsersRefresh').addEventListener('click',()=>loadErpUsers().catch(err=>msg('erpUserCreateMsg',err.message,false)));
$('erpUsersTable').addEventListener('click',async e=>{
 const button=e.target.closest('[data-save-user]');if(!button)return;
 const id=button.dataset.saveUser;
 const role=$('erpUsersTable').querySelector('[data-user-role="'+id+'"]');
 const enabled=$('erpUsersTable').querySelector('[data-user-enabled="'+id+'"]');
 const password=$('erpUsersTable').querySelector('[data-user-password="'+id+'"]');
 const payload={role:role.value,enabled:enabled.checked,password:password.value||null};
 button.disabled=true;
 try{await call('/users/'+id,{method:'PUT',body:JSON.stringify(payload)});msg('erpUserCreateMsg','User '+id+' updated.');await loadErpUsers();}
 catch(err){msg('erpUserCreateMsg',err.message,false);button.disabled=false;}
});




// Capacity-aware production planning. Only selected order IDs and user-entered estimates are sent.
$('aiPlanDate').value=new Date(Date.now()-new Date().getTimezoneOffset()*60000).toISOString().slice(0,10);
let aiPlanOrders=[];
$('aiPlanLoadOrders').addEventListener('click',async()=>{
 const button=$('aiPlanLoadOrders'),status=$('aiPlanStatus');
 button.disabled=true;status.textContent='Loading production orders…';
 $('aiPlanOrders').replaceChildren();$('aiPlanSummary').replaceChildren();$('aiPlanResult').replaceChildren();$('aiPlanRun').disabled=true;
 try{
  const rows=await call('/production-orders');
  aiPlanOrders=rows.filter(x=>!['COMPLETED','CANCELLED'].includes(String(x.status||'').toUpperCase())&&x.targetDate);
  if(!aiPlanOrders.length){status.textContent='No open orders with a target date were found. Add target dates to production orders first.';return;}
  $('aiPlanOrders').innerHTML='<div style="overflow:auto"><table class="erp-table"><thead><tr><th>Select</th><th>Order</th><th>Product</th><th>Target date</th><th>Status</th><th>Estimated hours</th><th>Priority (1–5)</th></tr></thead><tbody>'+
   aiPlanOrders.map((x,i)=>'<tr><td><input type="checkbox" data-plan-select="'+i+'" checked aria-label="Select '+esc(x.orderNumber)+'"></td><td>'+esc(x.orderNumber)+'</td><td>'+esc(x.productName)+'</td><td>'+esc(x.targetDate)+'</td><td>'+esc(x.status)+'</td><td><input type="number" min="0.01" max="10000" step="0.25" placeholder="Enter hours" data-plan-hours="'+i+'" aria-label="Estimated hours for '+esc(x.orderNumber)+'"></td><td><select data-plan-priority="'+i+'" aria-label="Priority for '+esc(x.orderNumber)+'">'+[1,2,3,4,5].map(n=>'<option value="'+n+'" '+(n===3?'selected':'')+'>'+n+'</option>').join('')+'</select></td></tr>').join('')+
   '</tbody></table></div>';
  $('aiPlanRun').disabled=false;status.textContent=aiPlanOrders.length+' eligible open order(s) loaded. Review estimated hours before generating.';
 }catch(error){status.textContent='Unable to load orders: '+error.message;}
 finally{button.disabled=false;}
});
$('aiPlanRun').addEventListener('click',async()=>{
 const button=$('aiPlanRun'),status=$('aiPlanStatus');
 try{
  const planningDate=$('aiPlanDate').value,capacity=Number($('aiPlanCapacity').value);
  if(!planningDate||!Number.isFinite(capacity)||capacity<=0||capacity>24)throw Error('Enter a planning date and daily capacity between 0 and 24 hours.');
  const orders=aiPlanOrders.map((order,index)=>({order,index}))
   .filter(x=>$('aiPlanOrders').querySelector('[data-plan-select="'+x.index+'"]')?.checked)
   .map(({order,index})=>({
    orderId:order.id,
    estimatedHours:Number($('aiPlanOrders').querySelector('[data-plan-hours="'+index+'"]').value),
    priority:Number($('aiPlanOrders').querySelector('[data-plan-priority="'+index+'"]').value)
   }));
  if(!orders.length)throw Error('Select at least one production order.');
  if(orders.some(x=>!Number.isFinite(x.estimatedHours)||x.estimatedHours<=0||x.estimatedHours>10000||!Number.isInteger(x.priority)||x.priority<1||x.priority>5))throw Error('Check each selected order’s estimated hours and priority.');
  button.disabled=true;status.textContent='Generating schedule…';$('aiPlanSummary').replaceChildren();$('aiPlanResult').replaceChildren();
  const report=await call('/ai/production-plan',{method:'POST',body:JSON.stringify({planningDate,dailyCapacityHours:capacity,orders})});
  const stats=[['Orders scheduled',report.order_count],['Days required',report.days_required],['Daily capacity',report.daily_capacity_hours+' hours']];
  $('aiPlanSummary').innerHTML=stats.map(([label,value])=>'<article><span>'+esc(label)+'</span><strong>'+esc(value)+'</strong></article>').join('');
  const rows=(report.schedule||[]).map(x=>({order:x.order_number,product:x.product_name,due:x.due_date,start:'Day '+x.start_day,startDate:x.planned_start_date,finish:x.planned_finish_date,hours:x.estimated_hours,priority:x.priority,status:x.schedule_status,late:x.late_by_days}));
  $('aiPlanResult').innerHTML=table(rows,[['Order',x=>x.order],['Product',x=>x.product],['Due date',x=>x.due],['Start date',x=>x.startDate],['Planned finish',x=>x.finish],['Hours',x=>x.hours],['Priority',x=>x.priority],['Schedule',x=>x.status],['Late days',x=>x.late]]);
  const readiness=(report.material_readiness||[]).map(order=>({order:order.order_number,product:order.product_name,code:order.product_code||'—',status:order.status,materials:(order.materials||[]).map(m=>({sku:m.material_sku||'—',name:m.material_name||'—',required:m.required??'—',available:m.available??'—',shortage:m.shortage??'—',unit:m.unit||'—',status:m.status||'—'}))}));
  const readinessHtml=readiness.map(order=>'<section class="panel"><h4>'+esc(order.order)+' · '+esc(order.product)+' ('+esc(order.code)+')</h4><p><b>Material readiness:</b> '+esc(order.status)+'</p>'+table(order.materials,[['SKU',x=>x.sku],['Material',x=>x.name],['Required',x=>x.required+' '+x.unit],['Available',x=>x.available+' '+x.unit],['Shortage',x=>x.shortage+' '+x.unit],['Status',x=>x.status]])+'</section>').join('');
  $('aiPlanResult').insertAdjacentHTML('beforeend','<h3>Material readiness (BOM + current stock)</h3>'+(readinessHtml||'<p>No material readiness data returned.</p>'));
  status.textContent=(report.note||'Schedule generated. Verify capacity and resources before production.')+' Daily utilization: '+(report.daily_utilization_pct||[]).map((x,i)=>'Day '+(i+1)+' '+x+'%').join(' · ');
 }catch(error){status.textContent='Unable to generate schedule: '+error.message;}
 finally{button.disabled=false;}
});

// Read-only AI stock risk report. The backend enforces ERP staff authorization.
$('aiStockRiskRefresh').addEventListener('click',async()=>{
 const button=$('aiStockRiskRefresh'),status=$('aiStockRiskStatus');
 button.disabled=true;status.textContent='Analyzing current stock…';
 $('aiStockRiskSummary').replaceChildren();$('aiStockRiskTable').replaceChildren();
 try{
  const report=await call('/ai/stock-risk');
  const moneyless=[
   ['Materials analyzed',report.item_count??0],
   ['Below reorder level',report.low_stock_count??0]
  ];
  $('aiStockRiskSummary').innerHTML=moneyless.map(([label,value])=>'<article><span>'+esc(label)+'</span><strong>'+esc(value)+'</strong></article>').join('');
  const rows=(report.results||[]).map(item=>({
   sku:item.sku,name:item.name,stock:item.current_stock+' '+item.unit,
   reorder:item.reorder_level+' '+item.unit,
   status:item.stock_status,
   suggested:item.suggested_reorder_qty+' '+item.unit
  }));
  $('aiStockRiskTable').innerHTML=table(rows,[
   ['SKU',x=>x.sku],['Material',x=>x.name],['Current stock',x=>x.stock],
   ['Reorder level',x=>x.reorder],['Risk',x=>x.status],
   ['Suggested reorder',x=>x.suggested]
  ]);
  status.textContent=report.note||'Analysis complete. Review suggestions before taking action.';
 }catch(error){
  status.textContent='Stock risk analysis unavailable: '+error.message;
 }finally{button.disabled=false;}
});


// AI cutting plan: sends only the requested dimensions to the authenticated backend proxy.
$('aiCutRun').addEventListener('click',async()=>{
 const button=$('aiCutRun'),status=$('aiCutStatus');
 const stockLength=Number($('aiCutStockLength').value),kerf=Number($('aiCutKerf').value),unit=$('aiCutUnit').value;
 const lines=$('aiCutDemand').value.split(/\r?\n/).map(x=>x.trim()).filter(Boolean);
 try{
  if(!Number.isFinite(stockLength)||stockLength<=0||!Number.isFinite(kerf)||kerf<0)throw Error('Enter a positive stock length and non-negative kerf.');
  const cuts=lines.map((line,index)=>{
   const parts=line.split(',');
   if(parts.length!==2)throw Error('Line '+(index+1)+' must use length,quantity format.');
   const length=Number(parts[0].trim()),quantity=Number(parts[1].trim());
   if(!Number.isFinite(length)||length<=0||!Number.isInteger(quantity)||quantity<1)throw Error('Line '+(index+1)+' has invalid length or quantity.');
   return {length,quantity};
  });
  if(!cuts.length)throw Error('Enter at least one cut requirement.');
  button.disabled=true;status.textContent='Generating cutting plan…';
  $('aiCutSummary').replaceChildren();$('aiCutPatterns').replaceChildren();
  const result=await call('/ai/cutting-plan',{method:'POST',body:JSON.stringify({unit,stock_length:stockLength,kerf,cuts})});
  const stats=[
   ['Stock bars required',result.bars_used],
   ['Pieces requested',result.pieces_requested],
   ['Kerf loss',result.total_kerf_loss+' '+result.unit],
   ['Remnant',result.total_remnant+' '+result.unit],
   ['Material utilization',result.material_utilization_pct+'%']
  ];
  $('aiCutSummary').innerHTML=stats.map(([label,value])=>'<article><span>'+esc(label)+'</span><strong>'+esc(value)+'</strong></article>').join('');
  const rows=(result.patterns||[]).map(pattern=>({
   bar:pattern.stock_bar,pieces:pattern.pieces,
   cuts:pattern.cut_lengths.map(value=>value+' '+result.unit).join(', '),
   kerf:pattern.kerf_loss+' '+result.unit,remnant:pattern.remnant+' '+result.unit
  }));
  $('aiCutPatterns').innerHTML=table(rows,[
   ['Stock bar',x=>x.bar],['Pieces',x=>x.pieces],['Cut lengths',x=>x.cuts],
   ['Kerf loss',x=>x.kerf],['Remaining offcut',x=>x.remnant]
  ]);
  status.textContent=result.note||'Plan generated. Verify dimensions before production.';
 }catch(error){status.textContent='Unable to generate plan: '+error.message;}
 finally{button.disabled=false;}
});
