const api='/api';
const editing={enquiries:null,workers:null,projects:null,quotations:null};
let csrfToken='';
async function loadCsrf(){const r=await fetch('/csrf',{credentials:'same-origin'});if(r.ok){const d=await r.json();csrfToken=d.token||'';const logout=document.getElementById('logoutCsrf');if(logout)logout.value=csrfToken}}
async function request(path,options={}){const method=(options.method||'GET').toUpperCase();const headers={'Content-Type':'application/json',...(options.headers||{})};if(!['GET','HEAD','OPTIONS'].includes(method)){if(!csrfToken)await loadCsrf();headers['X-XSRF-TOKEN']=csrfToken}const r=await fetch(api+path,{credentials:'same-origin',...options,headers});if(!r.ok){let msg='Request failed ('+r.status+')';try{const d=await r.json();msg=d.message||d.error||msg}catch{}throw new Error(msg)}if(r.status===204)return null;const type=r.headers.get('content-type')||'';return type.includes('application/json')?r.json():r.text()}
function formData(form){const o=Object.fromEntries(new FormData(form).entries());for(const k of ['quantity','experienceYears','assignedWorkerId','unitRate','customerId'])if(o[k]!==undefined&&o[k]!=='')o[k]=Number(o[k]);if(o.assignedWorkerId==='')delete o.assignedWorkerId;if(o.customerId==='')delete o.customerId;if(o.installationRequired!==undefined)o.installationRequired=o.installationRequired==='true';return o}
function say(id,msg,ok=true){const el=document.getElementById(id);if(el){el.textContent=msg;el.style.color=ok?'#16825c':'#c43d3d'}}
function esc(v){return String(v??'').replace(/[&<>\"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','\"':'&quot;',"'":'&#39;'}[c]))}
function actions(type,item){const id=Number(item.id);const pdf=type==='quotations'?'<a class="small-btn" href="/api/quotations/'+id+'/pdf">PDF</a>':'';return '<div class="item-actions"><button type="button" class="small-btn" data-action="edit" data-type="'+type+'" data-id="'+id+'">Edit</button><button type="button" class="small-btn danger" data-action="delete" data-type="'+type+'" data-id="'+id+'">Delete</button>'+pdf+'</div>'}
function renderList(id,items,type,summary,empty){const el=document.getElementById(id);el.innerHTML=items.slice().reverse().map(x=>'<div class="item"><span><b>'+summary(x)+'</b></span>'+actions(type,x)+'</div>').join('')||'<p class="muted">'+empty+'</p>'}
async function loadCustomerOptions(){
 const placeholders={projectCustomer:'Not linked to portal account',quoteCustomer:'Select a registered customer account',vendorQuoteCustomer:'Select customer account'};
 try{
  const customers=await request('/customers');
  for(const id of Object.keys(placeholders)){
   const select=document.getElementById(id);if(!select)continue;
   select.replaceChildren(new Option(placeholders[id],''));
   customers.forEach(customer=>select.add(new Option(customer.fullName+' · '+customer.email,String(customer.id))));
  }
  if(!customers.length)say('quoteMsg','No registered customer accounts yet. Ask the customer to create an account before preparing a quotation.',false);
  const vendorCustomer=document.getElementById('vendorQuoteCustomer');
  if(vendorCustomer && document.getElementById('quoteCustomer')) vendorCustomer.innerHTML=document.getElementById('quoteCustomer').innerHTML;
 }catch(e){
  console.warn('Customer list unavailable',e);
  const quoteSelect=document.getElementById('quoteCustomer');
  if(quoteSelect)quoteSelect.replaceChildren(new Option('Customer accounts could not be loaded — refresh the page',''));
  say('quoteMsg','Could not load registered customer accounts. Refresh the page and try again. '+e.message,false);
 }
}
['projectCustomer','quoteCustomer'].forEach(id=>document.getElementById(id)?.addEventListener('change',e=>{const name=e.target.form?.elements.namedItem('customerName');if(name&&e.target.value)name.value=e.target.selectedOptions[0].textContent.split(' · ')[0]}));
const configs={
 enquiries:{form:'enquiryForm',message:'enquiryMsg',path:'/enquiries',list:'enquiryList',fields:['customerName','phone','workType','material','dimensions','quantity','location','installationRequired','notes'],label:'Enquiry'},
 workers:{form:'workerForm',message:'workerMsg',path:'/workers',list:'workerList',fields:['fullName','phone','trade','experienceYears','workMode','availability','skillNotes'],label:'Worker'},
 projects:{form:'projectForm',message:'projectMsg',path:'/projects',list:'projectList',fields:['projectName','customerId','customerName','workType','location','status','targetDate','assignedWorkerId','notes'],label:'Project'},
 quotations:{form:'quoteForm',message:'quoteMsg',path:'/quotations',list:'quoteList',fields:['customerId','customerName','workDescription','material','quantity','unitRate','status'],label:'Quotation'}
};
function setForm(type,item){const c=configs[type],form=document.getElementById(c.form);for(const field of c.fields){const input=form.elements.namedItem(field);if(input)input.value=item[field]??''}editing[type]=item.id;const btn=form.querySelector('button[type=submit]');btn.textContent='Update '+c.label;say(c.message,'Editing '+c.label+' #'+item.id+'. Save changes or cancel.')}
function editRecord(type,id){const c=configs[type];request(c.path).then(items=>{const item=items.find(x=>x.id===id);if(item)setForm(type,item)}).catch(e=>say(c.message,e.message,false))}
async function deleteRecord(type,id){const c=configs[type];if(!confirm('Delete '+c.label+' #'+id+'? This cannot be undone.'))return;try{await request(c.path+'/'+id,{method:'DELETE'});if(editing[type]===id)cancelEdit(type);say(c.message,c.label+' deleted.');await refresh()}catch(e){say(c.message,e.message,false)}}
function cancelEdit(type){const c=configs[type],form=document.getElementById(c.form);editing[type]=null;form.reset();form.querySelector('button[type=submit]').textContent=type==='enquiries'?'Save Enquiry':type==='workers'?'Add Worker':type==='projects'?'Create Project':'Calculate & Save Quotation';}
function attachForm(type){const c=configs[type],form=document.getElementById(c.form);form.addEventListener('submit',async e=>{e.preventDefault();try{const data=formData(form),id=editing[type];const saved=await request(c.path+(id?'/'+id:''),{method:id?'PUT':'POST',body:JSON.stringify(data)});cancelEdit(type);say(c.message,id?c.label+' updated successfully.':c.label+' saved successfully.');if(type==='quotations'&&saved)say(c.message,'Quotation #'+saved.id+' saved. Total: ₹'+Number(saved.totalAmount).toLocaleString('en-IN'));await refresh()}catch(err){say(c.message,err.message,false)}})}
function currency(value){return '₹'+Number(value||0).toLocaleString('en-IN',{maximumFractionDigits:2})}
function renderBreakdown(id,items,key){
 const root=document.getElementById(id);if(!root)return;
 const counts={};items.forEach(item=>{const status=String(item[key]||'NEW').replace(/_/g,' ');counts[status]=(counts[status]||0)+1});
 const entries=Object.entries(counts).sort((a,b)=>b[1]-a[1]);const max=Math.max(1,...entries.map(x=>x[1]));
 root.innerHTML=entries.length?entries.map(([name,count])=>'<div class="bar-row"><div class="bar-label"><span>'+esc(name)+'</span><b>'+count+'</b></div><div class="bar-track"><span style="width:'+Math.round(count/max*100)+'%"></span></div></div>').join(''):'<p class="muted">No records available yet.</p>';
}
function renderAnalytics(enquiries,projects,quotations){
 const pending=enquiries.filter(x=>!['COMPLETED','CLOSED','CONVERTED'].includes(String(x.status||'NEW').toUpperCase())).length;
 const completed=projects.filter(x=>String(x.status||'').toUpperCase()==='COMPLETED').length;
 const active=projects.length-completed;
 const totalValue=quotations.reduce((sum,x)=>sum+Number(x.totalAmount||0),0);
 const approvedValue=quotations.filter(x=>String(x.status||'').toUpperCase()==='APPROVED').reduce((sum,x)=>sum+Number(x.totalAmount||0),0);
 document.getElementById('aPending').textContent=pending;
 document.getElementById('aActive').textContent=active;
 document.getElementById('aCompleted').textContent=completed;
 document.getElementById('aApprovedValue').textContent=currency(approvedValue);
 document.getElementById('aPipelineValue').textContent=currency(totalValue);
 renderBreakdown('enquiryAnalytics',enquiries,'status');
 renderBreakdown('projectAnalytics',projects,'status');
 renderBreakdown('quotationAnalytics',quotations,'status');
}
function renderPartnerSuppliers(suppliers){
 const root=document.getElementById('partnerList');
 if(!root)return;
 root.innerHTML=suppliers.slice().sort((a,b)=>String(b.createdAt||'').localeCompare(String(a.createdAt||''))).map(supplier=>{
  const status=String(supplier.status||'PENDING').toUpperCase();
  const actions=status==='PENDING'
   ? '<button type="button" class="small-btn" data-action="verify-supplier" data-id="'+Number(supplier.id)+'" data-status="VERIFIED">Verify & activate</button><button type="button" class="small-btn danger" data-action="verify-supplier" data-id="'+Number(supplier.id)+'" data-status="REJECTED">Reject</button>'
   : '<button type="button" class="small-btn" data-action="verify-supplier" data-id="'+Number(supplier.id)+'" data-status="PENDING">Return to pending</button>';
  return '<div class="item"><span><b>'+esc(supplier.companyName)+'</b><br>'+esc(supplier.contactName)+' · '+esc(supplier.phone)+'<br>'+esc(supplier.address)+'<br><b>Specialities:</b> '+esc(supplier.specialities||'Not provided')+'<br><b>Workshop details:</b> '+esc(supplier.workshopDetails||'Not provided')+'<br><b>Status:</b> '+esc(status)+(supplier.active?' · Active':' · Inactive')+'</span><div class="item-actions">'+actions+'</div></div>';
 }).join('')||'<p class="muted">No workshop registrations yet.</p>';
}
async function renderVendorAssignments(enquiries,suppliers){
 const root=document.getElementById('vendorAssignmentPanel');if(!root)return;root.replaceChildren();
 const heading=document.createElement('h3');heading.textContent='Verified vendor assignment';root.append(heading);
 const eligible=suppliers.filter(s=>s.active&&String(s.status).toUpperCase()==='VERIFIED');
 if(!enquiries.length){root.append(Object.assign(document.createElement('p'),{textContent:'Create an enquiry before assigning a vendor.'}));return;}
 for(const enquiry of enquiries){
  const card=document.createElement('div');card.className='item';
  const title=document.createElement('b');title.textContent='Enquiry #'+enquiry.id+' · '+(enquiry.customerName||'Customer');
  const select=document.createElement('select');select.setAttribute('aria-label','Verified vendor for enquiry '+enquiry.id);select.add(new Option('Select verified vendor',''));
  eligible.forEach(s=>select.add(new Option(s.companyName+' · '+(s.email||'No email'),String(s.id))));
  const assign=document.createElement('button');assign.type='button';assign.className='small-btn';assign.textContent='Assign vendor';
  const list=document.createElement('div');list.className='vendor-assignment-list';
  const status=document.createElement('p');status.className='muted';
  const refreshAssignments=async()=>{
   list.replaceChildren();
   try{
    const rows=await request('/enquiries/'+enquiry.id+'/assignments');
    if(!rows.length){status.textContent='No vendors assigned.';return;}
    status.textContent='';
    rows.forEach(a=>{
     const row=document.createElement('div');row.className='item';row.style.marginTop='8px';
     const info=document.createElement('span');info.textContent=a.companyName+' · '+a.status;
     row.append(info);
     if(a.status==='ASSIGNED'){
      const actions=document.createElement('div');actions.className='item-actions';
      const supplierRecord=suppliers.find(s=>Number(s.id)===Number(a.supplierId));
      if(!supplierRecord?.accountActivatedAt){
      const invite=document.createElement('button');invite.type='button';invite.className='small-btn';invite.textContent='Create account invite';
      invite.addEventListener('click',async()=>{
       invite.disabled=true;
       try{
        const result=await request('/enquiries/'+enquiry.id+'/assignments/vendor-invite/'+a.supplierId,{method:'POST'});
        const link=location.origin+'/vendor.html?invite='+encodeURIComponent(result.invitationToken);
        const field=document.createElement('textarea');field.readOnly=true;field.value=link;field.setAttribute('aria-label','One-time vendor invitation link');field.style.width='100%';field.style.marginTop='8px';
        const note=document.createElement('p');note.className='muted';note.textContent='Copy this one-time link and send it privately to the verified vendor. It expires in 24 hours and is shown only now.';
        row.append(note,field);field.focus();field.select();
       }catch(error){alert('Invite failed: '+error.message);}
       finally{invite.disabled=false;}
      });
      actions.append(invite);
      }else{
       const active=document.createElement('span');active.className='muted';active.textContent='Vendor account active';actions.append(active);
      }
      const revoke=document.createElement('button');revoke.type='button';revoke.className='small-btn danger';revoke.textContent='Revoke';revoke.addEventListener('click',async()=>{
       if(!confirm('Revoke this vendor’s access to the enquiry?'))return;
       try{await request('/enquiries/'+enquiry.id+'/assignments/'+a.assignmentId,{method:'DELETE'});await refreshAssignments();}catch(error){alert(error.message);}
      });
      actions.append(revoke);row.append(actions);
     }
     list.append(row);
    });
   }catch(error){status.textContent='Could not load assignments: '+error.message;}
  };
  assign.addEventListener('click',async()=>{
   const supplierId=Number(select.value);if(!Number.isSafeInteger(supplierId)||supplierId<1){alert('Select a verified vendor first.');return;}
   assign.disabled=true;try{await request('/enquiries/'+enquiry.id+'/assignments',{method:'POST',body:JSON.stringify({supplierId})});await refreshAssignments();}catch(error){alert('Assignment failed: '+error.message);}finally{assign.disabled=false;}
  });
  const controls=document.createElement('div');controls.className='item-actions';controls.append(select,assign);
  card.append(title,controls,status,list);root.append(card);await refreshAssignments();
 }
 if(!eligible.length){const note=document.createElement('p');note.className='muted';note.textContent='No verified active vendors are available. Verify a partner first.';root.append(note);}
}
async function loadAdminEnquiryDrawings(enquiries){
 const root=document.getElementById('enquiryDrawingPanel');if(!root)return;
 root.replaceChildren();
 const heading=document.createElement('h3');heading.textContent='Private technical drawings';root.append(heading);
 if(!enquiries.length){const empty=document.createElement('p');empty.className='muted';empty.textContent='No customer enquiries yet.';root.append(empty);return;}
 const results=await Promise.all(enquiries.map(async enquiry=>{
  try{return {enquiry,documents:await request('/enquiries/'+enquiry.id+'/documents')};}
  catch(error){return {enquiry,error};}
 }));
 let count=0;
 results.forEach(({enquiry,documents,error})=>{
  if(error){const p=document.createElement('p');p.className='muted';p.textContent='Enquiry #'+enquiry.id+': '+error.message;root.append(p);return;}
  if(!documents.length)return;
  const group=document.createElement('div');group.className='item';
  const details=document.createElement('span');const title=document.createElement('b');title.textContent='Enquiry #'+enquiry.id+' · '+(enquiry.customerName||'Customer');details.append(title);
  documents.forEach(document=>{
   count++;const line=document.createElement('p');line.textContent=document.fileName+' · '+document.contentType+' · '+Math.ceil(document.sizeBytes/1024)+' KB';const button=document.createElement('button');button.type='button';button.className='small-btn';button.textContent='Secure download';button.dataset.action='download-enquiry-drawing';button.dataset.enquiryId=String(enquiry.id);button.dataset.documentId=String(document.documentId);line.append(' ',button);details.append(line);
  });
  group.append(details);root.append(group);
 });
 if(!count){const p=document.createElement('p');p.className='muted';p.textContent='No verified enquiry drawings have been uploaded.';root.append(p);}
}
async function downloadEnquiryDrawing(button){
 const enquiryId=Number(button.dataset.enquiryId),documentId=Number(button.dataset.documentId);
 if(!Number.isSafeInteger(enquiryId)||!Number.isSafeInteger(documentId))return;
 button.disabled=true;
 try{const result=await request('/enquiries/'+enquiryId+'/documents/'+documentId+'/download-url',{method:'POST'});window.location.assign(result.downloadUrl);}
 catch(error){alert('Drawing download failed: '+error.message);}
 finally{button.disabled=false;}
}
async function refresh(){try{const d=await request('/dashboard');sEnq.textContent=d.enquiries;sWorkers.textContent=d.workers;sProjects.textContent=d.projects;sQuotes.textContent=d.quotations;const [e,w,p,q,suppliers]=await Promise.all([request('/enquiries'),request('/workers'),request('/projects'),request('/quotations'),request('/suppliers')]);
renderAnalytics(e,p,q);
renderList('enquiryList',e,'enquiries',x=>esc(x.customerName)+'<br>'+esc(x.workType)+' · '+esc(x.phone)+' · '+esc(x.status||'New'),'No enquiries yet.');
loadAdminEnquiryDrawings(e);
renderPartnerSuppliers(suppliers);
renderVendorAssignments(e,suppliers);
const supplierSelect=document.getElementById('vendorQuoteSupplier');
if(supplierSelect){const selected=supplierSelect.value;supplierSelect.replaceChildren(new Option('Select verified supplier',''));suppliers.filter(s=>s.active&&String(s.status).toUpperCase()==='VERIFIED').forEach(s=>supplierSelect.add(new Option(s.companyName+' · '+(s.specialities||''),String(s.id))));supplierSelect.value=selected;}
const enquirySelect=document.getElementById('vendorQuoteEnquiry');
const customerSelect=document.getElementById('vendorQuoteCustomer');
if(enquirySelect){const selected=enquirySelect.value;const customerId=customerSelect?.value;enquirySelect.replaceChildren(new Option('Select customer enquiry',''));e.filter(x=>x.customerId&&(!customerId||String(x.customerId)===customerId)).forEach(x=>enquirySelect.add(new Option('#'+x.id+' · '+x.workType+' · '+x.customerName,String(x.id))));enquirySelect.value=selected;}
renderList('workerList',w,'workers',x=>esc(x.fullName)+'<br>'+esc(x.trade)+' · '+(x.experienceYears||0)+' yrs · '+esc(x.phone),'No workers added yet.');
renderList('projectList',p,'projects',x=>esc(x.projectName)+'<br>'+esc(x.customerName)+' · '+esc(x.location||'Location pending')+' · '+esc(x.status),'No projects created yet.');
const updateProject=document.getElementById('updateProject');if(updateProject){const selected=updateProject.value;updateProject.replaceChildren(new Option('Select project',''));p.forEach(x=>updateProject.add(new Option(x.projectName+' (#'+x.id+')',String(x.id))));updateProject.value=selected;;}refreshProjectDependencies(p);
renderList('quoteList',q,'quotations',x=>esc(x.customerName)+'<br>'+esc(x.workDescription)+' · '+x.quantity+' × ₹'+x.unitRate+'<br><b>Total: ₹'+Number(x.totalAmount).toLocaleString('en-IN')+'</b>','No quotations yet.');
}catch(e){console.error(e);if(e.message.includes('401')||e.message.includes('403'))location.href='/login.html'}}
document.addEventListener('click',async event=>{
 const button=event.target.closest('button[data-action]');
 if(!button)return;
 if(button.dataset.action==='download-enquiry-drawing'){await downloadEnquiryDrawing(button);return;}
 const id=Number(button.dataset.id);
 if(button.dataset.action==='verify-supplier'){
  const status=button.dataset.status;
  const actionLabel=status==='VERIFIED'?'verify and activate':status==='REJECTED'?'reject':'return to pending';
  if(!confirm('Are you sure you want to '+actionLabel+' this supplier?'))return;
  button.disabled=true;
  try{
   await request('/suppliers/'+id+'/verification',{method:'PUT',body:JSON.stringify({status})});
   say('partnerList','Supplier #'+id+' updated to '+status+'.');
   await refresh();
  }catch(error){button.disabled=false;alert('Supplier update failed: '+error.message)}
  return;
 }
 const type=button.dataset.type;
 if(button.dataset.action==='edit')editRecord(type,id);
 if(button.dataset.action==='delete')deleteRecord(type,id);
});
document.getElementById('vendorQuoteCustomer')?.addEventListener('change',()=>refresh());
document.getElementById('vendorQuoteForm')?.addEventListener('submit',async e=>{
 e.preventDefault();const form=e.currentTarget;const data=Object.fromEntries(new FormData(form).entries());
 for(const key of ['supplierId','customerId','enquiryId','quantity','unitRate','leadTimeDays'])data[key]=Number(data[key]);
 data.unitRate=Number(data.unitRate);
 if(!data.validUntil)data.validUntil=null;
 try{
  const saved=await request('/vendor-quotations',{method:'POST',body:JSON.stringify(data)});
  form.reset();say('vendorQuoteMsg','Vendor offer #'+saved.id+' saved as DRAFT. Review and mark SENT only after confirming terms with the supplier.');
  await refresh();
 }catch(error){say('vendorQuoteMsg',error.message,false);}
});
document.getElementById('projectUpdateForm')?.addEventListener('submit',async e=>{e.preventDefault();const form=e.currentTarget;const data=Object.fromEntries(new FormData(form).entries());const id=Number(data.projectId);delete data.projectId;try{await request('/projects/'+id+'/updates',{method:'POST',body:JSON.stringify(data)});form.reset();say('projectUpdateMsg','Project update published to the customer portal.');await refresh()}catch(err){say('projectUpdateMsg',err.message,false)}});
Object.keys(configs).forEach(attachForm);
loadCsrf().then(async()=>{await loadCustomerOptions();await refresh();await refreshPayments()});

async function refreshPayments(){
 const [payments,quotes]=await Promise.all([request('/payments'),request('/quotations')]);
 const select=document.getElementById('paymentQuotation');
 if(select){const current=select.value;select.replaceChildren(new Option('Select quotation',''));
  quotes.forEach(q=>{const paid=payments.filter(p=>p.quotationId===q.id).reduce((s,p)=>s+Number(p.amount),0);
   const due=Math.max(0,Number(q.totalAmount||0)-paid);
   if(due>0)select.add(new Option('#'+q.id+' · '+q.customerName+' · Due ₹'+due.toLocaleString('en-IN'),String(q.id)));
  });select.value=current;
 }
 const total=payments.reduce((s,p)=>s+Number(p.amount||0),0);
 const amountEl=document.getElementById('paymentsCollected');if(amountEl)amountEl.textContent=currency(total);
 const list=document.getElementById('paymentList');if(list)list.innerHTML=payments.length?payments.map(p=>'<div class="item"><span><b>₹'+Number(p.amount).toLocaleString('en-IN')+'</b> · '+esc(p.customerName)+'<br>Quotation #'+p.quotationId+' · '+esc(p.method)+' · '+esc(p.reference||'No reference')+'<br><small>'+esc(String(p.paidAt||'').replace('T',' '))+'</small></span></div>').join(''):'<p class="muted">No payment entries yet.</p>';
}
document.getElementById('paymentForm')?.addEventListener('submit',async e=>{
 e.preventDefault();const form=e.currentTarget;const data=Object.fromEntries(new FormData(form).entries());
 data.quotationId=Number(data.quotationId);data.amount=Number(data.amount);
 try{await request('/payments',{method:'POST',body:JSON.stringify(data)});form.reset();say('paymentMsg','Payment entry saved. Outstanding balance updated.');await refreshPayments();}
 catch(err){say('paymentMsg',err.message,false)}
});

const workerSkillInput=document.querySelector('#workerMatchForm input[name="workType"]');
const workerSkillSuggestions=document.getElementById('workerSkillSuggestions');
workerSkillInput?.addEventListener('input',async()=>{
 const prefix=workerSkillInput.value.trim();
 if(prefix.length<2){workerSkillSuggestions?.replaceChildren();return}
 try{
  const suggestions=await request('/workers/suggest?prefix='+encodeURIComponent(prefix));
  workerSkillSuggestions?.replaceChildren(...suggestions.map(skill=>new Option(skill,skill)));
 }catch(error){console.debug('Skill suggestions unavailable',error.message)}
});
document.getElementById('workerMatchForm')?.addEventListener('submit',async event=>{
 event.preventDefault();
 const form=event.currentTarget;
 const query=new FormData(form).get('workType')?.trim()||'';
 const list=document.getElementById('workerMatchList');
 try{
  const matches=await request('/workers/match?workType='+encodeURIComponent(query));
  list.innerHTML=matches.length?matches.map(worker=>'<div class="item"><span><b>'+esc(worker.fullName)+'</b><br>'+esc(worker.trade)+' · '+esc(worker.availability||'UNKNOWN')+' · '+Number(worker.experienceYears||0)+' years experience<br><small>'+esc(worker.skillNotes||'No skill notes')+'</small></span><strong>'+worker.matchScore+'% match</strong></div>').join(''):'<p class="muted">No matching workers found. Add trade or skill notes in the Worker Directory.</p>';
  say('workerMatchMsg',matches.length+' matching worker(s) found.');
 }catch(error){say('workerMatchMsg',error.message,false);list.innerHTML=''}
});


async function refreshProjectDependencies(projects){
 const projectSelect=document.getElementById('dependencyProject');
 const prerequisiteSelect=document.getElementById('dependencyPrerequisite');
 if(!projectSelect||!prerequisiteSelect)return;
 const selectedProject=projectSelect.value,selectedPrerequisite=prerequisiteSelect.value;
 projectSelect.replaceChildren(new Option('Select project',''));
 prerequisiteSelect.replaceChildren(new Option('Select prerequisite',''));
 projects.forEach(project=>{
  const label=project.projectName+' (#'+project.id+')';
  projectSelect.add(new Option(label,String(project.id)));
  prerequisiteSelect.add(new Option(label,String(project.id)));
 });
 projectSelect.value=selectedProject;
 prerequisiteSelect.value=selectedPrerequisite;
 if(selectedProject)await loadDependenciesForProject(selectedProject);
}

async function loadDependenciesForProject(projectId){
 const root=document.getElementById('dependencyList');
 if(!root)return;
 try{
  const result=await request('/projects/'+encodeURIComponent(projectId)+'/dependencies');
  root.innerHTML=result.dependencies.length?result.dependencies.map(edge=>
   '<div class="item"><span><b>'+esc(edge.dependsOnProjectName)+'</b> must finish before project #'+esc(edge.projectId)+'</span>'+
   '<button type="button" class="small-btn danger" data-action="remove-dependency" data-project-id="'+esc(edge.projectId)+'" data-prerequisite-id="'+esc(edge.dependsOnProjectId)+'">Remove</button></div>'
  ).join(''):'<p class="muted">No prerequisites configured for this project.</p>';
 }catch(error){root.textContent=error.message}
}

document.getElementById('dependencyProject')?.addEventListener('change',event=>{
 loadDependenciesForProject(event.target.value);
});
document.getElementById('dependencyForm')?.addEventListener('submit',async event=>{
 event.preventDefault();
 const form=event.currentTarget;
 const data=Object.fromEntries(new FormData(form).entries());
 const projectId=Number(data.projectId),dependsOnProjectId=Number(data.dependsOnProjectId);
 try{
  await request('/projects/'+projectId+'/dependencies',{method:'POST',body:JSON.stringify({dependsOnProjectId})});
  say('dependencyMsg','Dependency saved. Prerequisite must be completed first.');
  await loadDependenciesForProject(projectId);
 }catch(error){say('dependencyMsg',error.message,false)}
});
document.getElementById('loadDependencyOrder')?.addEventListener('click',async()=>{
 const root=document.getElementById('dependencyOrder');
 try{
  const result=await request('/projects/dependency-order');
  root.innerHTML='<h3>Valid project execution order</h3>'+result.executionOrder.map((project,index)=>
   '<div class="item"><span><b>'+(index+1)+'. '+esc(project.projectName)+'</b><br><small>'+esc(project.status||'PLANNING')+'</small></span></div>'
  ).join('')||'<p class="muted">No projects available.</p>';
  say('dependencyMsg',result.projectCount+' projects ordered using topological sort.');
 }catch(error){root.textContent=error.message;say('dependencyMsg',error.message,false)}
});
document.addEventListener('click',async event=>{
 const button=event.target.closest('button[data-action="remove-dependency"]');
 if(!button)return;
 const projectId=button.dataset.projectId,prerequisiteId=button.dataset.prerequisiteId;
 try{
  await request('/projects/'+projectId+'/dependencies/'+prerequisiteId,{method:'DELETE'});
  await loadDependenciesForProject(projectId);
  say('dependencyMsg','Dependency removed.');
 }catch(error){say('dependencyMsg',error.message,false)}
});
