const api='/api';
const editing={enquiries:null,workers:null,projects:null,quotations:null};
let csrfToken='';
async function loadCsrf(){const r=await fetch('/csrf',{credentials:'same-origin'});if(r.ok){const d=await r.json();csrfToken=d.token||'';const logout=document.getElementById('logoutCsrf');if(logout)logout.value=csrfToken}}
async function request(path,options={}){const method=(options.method||'GET').toUpperCase();const headers={'Content-Type':'application/json',...(options.headers||{})};if(!['GET','HEAD','OPTIONS'].includes(method)){if(!csrfToken)await loadCsrf();headers['X-XSRF-TOKEN']=csrfToken}const r=await fetch(api+path,{credentials:'same-origin',...options,headers});if(!r.ok){let msg='Request failed ('+r.status+')';try{const d=await r.json();msg=d.message||d.error||msg}catch{}throw new Error(msg)}if(r.status===204)return null;const type=r.headers.get('content-type')||'';return type.includes('application/json')?r.json():r.text()}
function formData(form){const o=Object.fromEntries(new FormData(form).entries());for(const k of ['quantity','experienceYears','assignedWorkerId','unitRate','customerId'])if(o[k]!==undefined&&o[k]!=='')o[k]=Number(o[k]);if(o.assignedWorkerId==='')delete o.assignedWorkerId;if(o.customerId==='')delete o.customerId;if(o.installationRequired!==undefined)o.installationRequired=o.installationRequired==='true';return o}
function say(id,msg,ok=true){const el=document.getElementById(id);if(el){el.textContent=msg;el.style.color=ok?'#16825c':'#c43d3d'}}
function esc(v){return String(v??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]))}
function actions(type,item){const id=Number(item.id);const pdf=type==='quotations'?'<a class="small-btn" href="/api/quotations/'+id+'/pdf">PDF</a>':'';return '<div class="item-actions"><button type="button" class="small-btn" data-action="edit" data-type="'+type+'" data-id="'+id+'">Edit</button><button type="button" class="small-btn danger" data-action="delete" data-type="'+type+'" data-id="'+id+'">Delete</button>'+pdf+'</div>'}
function renderList(id,items,type,summary,empty){const el=document.getElementById(id);el.innerHTML=items.slice().reverse().map(x=>'<div class="item"><span><b>'+summary(x)+'</b></span>'+actions(type,x)+'</div>').join('')||'<p class="muted">'+empty+'</p>'}
async function loadCustomerOptions(){
 const placeholders={projectCustomer:'Not linked to portal account',quoteCustomer:'Select a registered customer account'};
 try{
  const customers=await request('/customers');
  for(const id of Object.keys(placeholders)){
   const select=document.getElementById(id);if(!select)continue;
   select.replaceChildren(new Option(placeholders[id],''));
   customers.forEach(customer=>select.add(new Option(customer.fullName+' · '+customer.email,String(customer.id))));
  }
  if(!customers.length)say('quoteMsg','No registered customer accounts yet. Ask the customer to create an account before preparing a quotation.',false);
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
async function refresh(){try{const d=await request('/dashboard');sEnq.textContent=d.enquiries;sWorkers.textContent=d.workers;sProjects.textContent=d.projects;sQuotes.textContent=d.quotations;const [e,w,p,q]=await Promise.all([request('/enquiries'),request('/workers'),request('/projects'),request('/quotations')]);
renderList('enquiryList',e,'enquiries',x=>esc(x.customerName)+'<br>'+esc(x.workType)+' · '+esc(x.phone)+' · '+esc(x.status||'New'),'No enquiries yet.');
renderList('workerList',w,'workers',x=>esc(x.fullName)+'<br>'+esc(x.trade)+' · '+(x.experienceYears||0)+' yrs · '+esc(x.phone),'No workers added yet.');
renderList('projectList',p,'projects',x=>esc(x.projectName)+'<br>'+esc(x.customerName)+' · '+esc(x.location||'Location pending')+' · '+esc(x.status),'No projects created yet.');
const updateProject=document.getElementById('updateProject');if(updateProject){const selected=updateProject.value;updateProject.replaceChildren(new Option('Select project',''));p.forEach(x=>updateProject.add(new Option(x.projectName+' (#'+x.id+')',String(x.id))));updateProject.value=selected;}
renderList('quoteList',q,'quotations',x=>esc(x.customerName)+'<br>'+esc(x.workDescription)+' · '+x.quantity+' × ₹'+x.unitRate+'<br><b>Total: ₹'+Number(x.totalAmount).toLocaleString('en-IN')+'</b>','No quotations yet.');
}catch(e){console.error(e);if(e.message.includes('401')||e.message.includes('403'))location.href='/login.html'}}
document.addEventListener('click',event=>{const button=event.target.closest('button[data-action]');if(!button)return;const type=button.dataset.type,id=Number(button.dataset.id);if(button.dataset.action==='edit')editRecord(type,id);if(button.dataset.action==='delete')deleteRecord(type,id)});
document.getElementById('projectUpdateForm')?.addEventListener('submit',async e=>{e.preventDefault();const form=e.currentTarget;const data=Object.fromEntries(new FormData(form).entries());const id=Number(data.projectId);delete data.projectId;try{await request('/projects/'+id+'/updates',{method:'POST',body:JSON.stringify(data)});form.reset();say('projectUpdateMsg','Project update published to the customer portal.');await refresh()}catch(err){say('projectUpdateMsg',err.message,false)}});
Object.keys(configs).forEach(attachForm);
loadCsrf().then(async()=>{await loadCustomerOptions();await refresh()});
