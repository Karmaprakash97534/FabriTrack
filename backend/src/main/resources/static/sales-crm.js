(function(){
  const root=document.getElementById('sales-crm');
  if(!root)return;
  const form=document.getElementById('crmLeadForm');
  const list=document.getElementById('crmLeadList');
  const searchForm=document.getElementById('crmSearchForm');
  const stages=['NEW','CONTACTED','QUALIFIED','DEMO_SCHEDULED','DEMO_COMPLETED','PROPOSAL_SENT','WON','LOST'];
  let csrf='';
  let leads=[];
  const today=new Date().toISOString().slice(0,10);
  const el=id=>document.getElementById(id);
  const setMessage=(message,ok=true)=>{const node=el('crmFormMessage');node.textContent=message;node.style.color=ok?'#16825c':'#c43d3d'};
  async function token(){if(csrf)return csrf;const response=await fetch('/csrf',{credentials:'same-origin'});if(response.ok){const data=await response.json();csrf=data.token||''}return csrf}
  async function api(path,options={}){
    const method=(options.method||'GET').toUpperCase();
    const headers={'Content-Type':'application/json',...(options.headers||{})};
    if(!['GET','HEAD','OPTIONS'].includes(method))headers['X-XSRF-TOKEN']=await token();
    const response=await fetch('/api/sales/leads'+path,{credentials:'same-origin',...options,headers});
    if(!response.ok){let message='Request failed ('+response.status+')';try{const data=await response.json();message=data.message||data.error||message}catch{}throw new Error(message)}
    return response.status===204?null:response.json();
  }
  function metric(id,value){el(id).textContent=String(value)}
  function updateMetrics(){
    metric('crmTotal',leads.length);
    metric('crmOpen',leads.filter(x=>!['WON','LOST'].includes(x.status)).length);
    metric('crmDue',leads.filter(x=>x.nextFollowUpDate&&x.nextFollowUpDate<=today&&!['WON','LOST'].includes(x.status)).length);
    metric('crmWon',leads.filter(x=>x.status==='WON').length);
  }
  function make(tag,cls,text){const node=document.createElement(tag);if(cls)node.className=cls;if(text!==undefined)node.textContent=text;return node}
  function render(){
    updateMetrics();list.replaceChildren();
    if(!leads.length){list.append(make('p','muted','No leads match this search. Add your first B2B prospect above.'));return}
    leads.forEach(lead=>{
      const card=make('article','crm-lead-card');
      const top=make('div','crm-lead-top');
      const identity=make('div','');identity.append(make('h3','',lead.companyName||'Unnamed company'),make('p','crm-contact',(lead.contactName||'')+' · '+(lead.businessEmail||'')));
      const badge=make('span','crm-stage',String(lead.status||'NEW').replaceAll('_',' '));top.append(identity,badge);card.append(top);
      const details=make('p','crm-details',[lead.city,lead.industry,lead.phone,lead.source,lead.owner?'Owner: '+lead.owner:''].filter(Boolean).join(' · '));card.append(details);
      if(lead.notes)card.append(make('p','crm-notes',lead.notes));
      const due=lead.nextFollowUpDate?make('p',lead.nextFollowUpDate<today?'crm-overdue':'crm-followup',(lead.nextFollowUpDate<today?'Overdue follow-up: ':'Next follow-up: ')+lead.nextFollowUpDate):make('p','crm-followup','No follow-up date set');
      card.append(due);
      const actions=make('div','crm-stage-actions');
      const stage=document.createElement('select');stage.setAttribute('aria-label','New lead stage');
      stages.forEach(value=>stage.add(new Option(value.replaceAll('_',' '),value)));
      stage.value=lead.status||'NEW';
      const reason=document.createElement('input');reason.placeholder='Lost reason (required for LOST)';reason.maxLength=500;reason.setAttribute('aria-label','Lost reason');
      const save=make('button','small-btn','Save stage');save.type='button';
      save.addEventListener('click',async()=>{
        try{await api('/'+lead.id+'/status',{method:'PATCH',body:JSON.stringify({status:stage.value,lostReason:reason.value})});await load();setMessage('Lead #'+lead.id+' updated.')}
        catch(error){setMessage(error.message,false)}
      });
      actions.append(stage,reason,save);card.append(actions);list.append(card);
    });
  }
  async function load(){
    const query=new URLSearchParams(new FormData(searchForm));
    leads=await api('?'+query.toString());render();
  }
  form.addEventListener('submit',async event=>{
    event.preventDefault();
    const data=Object.fromEntries(new FormData(form).entries());
    for(const key of ['phone','city','industry','owner','notes','nextFollowUpDate'])if(!data[key])data[key]=null;
    try{await api('',{method:'POST',body:JSON.stringify(data)});form.reset();setMessage('Lead saved successfully.');await load()}
    catch(error){setMessage(error.message,false)}
  });
  searchForm.addEventListener('submit',event=>{event.preventDefault();load().catch(error=>setMessage(error.message,false))});
  el('crmRefresh').addEventListener('click',()=>load().catch(error=>setMessage(error.message,false)));
  load().catch(error=>{list.textContent=error.message;if(error.message.includes('401')||error.message.includes('403'))list.append(make('p','muted','Please sign in with an admin account and reload this page.'))});
})();