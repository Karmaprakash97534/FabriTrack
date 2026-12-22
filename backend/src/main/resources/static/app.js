const api='/api';
async function request(path,options={}){const r=await fetch(api+path,{headers:{'Content-Type':'application/json'},...options});if(!r.ok){let msg='Request failed';try{msg=(await r.json()).message||msg}catch{}throw new Error(msg)}return r.json()}
function formData(form){const o=Object.fromEntries(new FormData(form).entries());for(const k of ['quantity','experienceYears','assignedWorkerId'])if(o[k]!==undefined&&o[k]!=='')o[k]=Number(o[k]);if(o.assignedWorkerId==='')delete o.assignedWorkerId;if(o.installationRequired!==undefined)o.installationRequired=o.installationRequired==='true';return o}
function say(id,msg,ok=true){const el=document.getElementById(id);el.textContent=msg;el.style.color=ok?'#16825c':'#c43d3d'}
async function refresh(){try{const d=await request('/dashboard');sEnq.textContent=d.enquiries;sWorkers.textContent=d.workers;sProjects.textContent=d.projects;sQuotes.textContent=d.quotations;
const [w,p,q]=await Promise.all([request('/workers'),request('/projects'),request('/quotations')]);
workerList.innerHTML=w.slice().reverse().map(x=>`<div class="item"><span><b>${esc(x.fullName)}</b><br>${esc(x.trade)} · ${x.experienceYears||0} yrs · ${esc(x.phone)}</span><span class="tag">${esc(x.availability)}</span></div>`).join('')||'<p class="muted">No workers added yet.</p>';
projectList.innerHTML=p.slice().reverse().map(x=>`<div class="item"><span><b>${esc(x.projectName)}</b><br>${esc(x.customerName)} · ${esc(x.location||'Location pending')}</span><span class="tag">${esc(x.status)}</span></div>`).join('')||'<p class="muted">No projects created yet.</p>';
quoteList.innerHTML=q.slice().reverse().map(x=>`<div class="item"><span><b>${esc(x.customerName)}</b><br>${esc(x.workDescription)} · ${x.quantity} × ₹${x.unitRate}</span><b>₹${Number(x.totalAmount).toLocaleString('en-IN')}</b></div>`).join('')||'<p class="muted">No quotations yet.</p>';
}catch(e){console.error(e)}}
function esc(v){return String(v??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]))}
enquiryForm.addEventListener('submit',async e=>{e.preventDefault();try{await request('/enquiries',{method:'POST',body:JSON.stringify(formData(e.target))});e.target.reset();say('enquiryMsg','Enquiry saved successfully.');refresh()}catch(x){say('enquiryMsg',x.message,false)}});
workerForm.addEventListener('submit',async e=>{e.preventDefault();try{await request('/workers',{method:'POST',body:JSON.stringify(formData(e.target))});e.target.reset();say('workerMsg','Worker added.');refresh()}catch(x){say('workerMsg',x.message,false)}});
projectForm.addEventListener('submit',async e=>{e.preventDefault();try{await request('/projects',{method:'POST',body:JSON.stringify(formData(e.target))});e.target.reset();say('projectMsg','Project created.');refresh()}catch(x){say('projectMsg',x.message,false)}});
quoteForm.addEventListener('submit',async e=>{e.preventDefault();try{const q=await request('/quotations',{method:'POST',body:JSON.stringify(formData(e.target))});say('quoteMsg',`Quotation #${q.id} saved. Total: ₹${Number(q.totalAmount).toLocaleString('en-IN')}`);e.target.reset();refresh()}catch(x){say('quoteMsg',x.message,false)}});
refresh();
