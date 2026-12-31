const authCard=document.getElementById('authCard');
const portal=document.getElementById('portal');
const authMessage=document.getElementById('authMessage');
let csrfToken='';
async function csrf(){if(csrfToken)return csrfToken;const r=await fetch('/csrf',{credentials:'same-origin'});if(!r.ok)throw new Error('Secure session could not start. Refresh the page.');const d=await r.json();csrfToken=d.token;return csrfToken;}
async function api(path,options={}){const token=await csrf();const headers={...(options.headers||{}),'X-XSRF-TOKEN':token};if(options.body)headers['Content-Type']='application/json';const r=await fetch(path,{...options,credentials:'same-origin',headers});if(r.status===204)return null;const data=await r.json().catch(()=>({}));if(!r.ok)throw new Error(data.message||data.error||'Request failed');return data;}
function formData(form){return Object.fromEntries(new FormData(form).entries());}
function message(el,text,isError=false){el.textContent=text;el.className=isError?'message customer-error':'message';}
function authMode(register){document.getElementById('loginForm').classList.toggle('customer-hidden',register);document.getElementById('registerForm').classList.toggle('customer-hidden',!register);document.getElementById('forgotPasswordForm').classList.add('customer-hidden');document.getElementById('resetPasswordForm').classList.add('customer-hidden');document.getElementById('forgotPasswordLink').classList.toggle('customer-hidden',register);const loginTab=document.getElementById('showLogin'),registerTab=document.getElementById('showRegister');loginTab.classList.toggle('active',!register);registerTab.classList.toggle('active',register);loginTab.setAttribute('aria-pressed',String(!register));registerTab.setAttribute('aria-pressed',String(register));document.getElementById('authHeading').textContent=register?'Create your account':'Welcome back';document.getElementById('authSubtitle').textContent=register?'Set up your account to manage fabrication enquiries and project updates.':'Sign in to continue to your customer workspace.';document.querySelector('.google-login-button').classList.toggle('customer-hidden',register);authMessage.textContent='';}
document.getElementById('forgotPasswordLink').addEventListener('click',()=>{document.getElementById('loginForm').classList.add('customer-hidden');document.getElementById('registerForm').classList.add('customer-hidden');document.getElementById('forgotPasswordForm').classList.remove('customer-hidden');document.getElementById('forgotPasswordLink').classList.add('customer-hidden');document.getElementById('showLogin').classList.add('active');document.getElementById('showRegister').classList.remove('active');document.getElementById('authHeading').textContent='Forgot password';document.getElementById('authSubtitle').textContent='We will email you a secure password reset link.';document.querySelector('.google-login-button').classList.add('customer-hidden');authMessage.textContent='';});
document.getElementById('backToLoginFromForgot').addEventListener('click',()=>authMode(false));
const resetToken=new URLSearchParams(location.search).get('resetToken');
if(resetToken){document.getElementById('loginForm').classList.add('customer-hidden');document.getElementById('registerForm').classList.add('customer-hidden');document.getElementById('forgotPasswordLink').classList.add('customer-hidden');document.querySelector('.customer-tabs').classList.add('customer-hidden');document.querySelector('.google-login-button').classList.add('customer-hidden');document.getElementById('resetPasswordForm').classList.remove('customer-hidden');document.getElementById('authHeading').textContent='Create a new password';document.getElementById('authSubtitle').textContent='Set a new password for your FabriTrack account.';}
document.getElementById('forgotPasswordForm').addEventListener('submit',async e=>{e.preventDefault();try{const result=await api('/api/customer/forgot-password',{method:'POST',body:JSON.stringify(formData(e.currentTarget))});message(authMessage,result.message||'If the account exists, reset instructions have been sent.');e.currentTarget.reset();}catch(err){message(authMessage,'Unable to process the request right now. Please try again later.',true);}});
document.getElementById('resetPasswordForm').addEventListener('submit',async e=>{e.preventDefault();const data=formData(e.currentTarget);if(data.password!==data.confirmPassword){message(authMessage,'Passwords do not match.',true);return;}try{const result=await api('/api/customer/reset-password',{method:'POST',body:JSON.stringify({token:resetToken,password:data.password})});e.currentTarget.reset();history.replaceState({},document.title,location.pathname);document.querySelector('.customer-tabs').classList.remove('customer-hidden');authMode(false);message(authMessage,result.message||'Password reset successfully. Please sign in.');}catch(err){message(authMessage,err.message,true);}});
document.getElementById('showLogin').addEventListener('click',()=>authMode(false));
document.getElementById('showRegister').addEventListener('click',()=>authMode(true));
async function loadPortal(){const me=await api('/api/customer/me');authCard.classList.add('customer-hidden');portal.classList.remove('customer-hidden');document.getElementById('customerName').textContent=me.fullName;document.getElementById('customerEmail').textContent=me.email;document.getElementById('profileForm').elements.fullName.value=me.fullName;document.getElementById('profileForm').elements.phone.value=me.phone;await Promise.all([loadEnquiries(),loadProjects(),loadQuotations(),loadPayments()]);}
async function loadEnquiries(){const box=document.getElementById('myEnquiries');try{const items=await api('/api/customer/enquiries');box.replaceChildren();if(!items.length){box.textContent='No enquiries yet. Submit your first request above.';return;}items.forEach(item=>{const article=document.createElement('article');const title=document.createElement('strong');title.textContent=item.workType+' · '+(item.material||'Material not specified');const status=document.createElement('span');status.className='customer-status';status.textContent=item.status||'NEW';const details=document.createElement('p');details.textContent='Enquiry #'+item.id+' · Qty '+item.quantity+' · '+(item.location||'Location not added');article.append(title,status,details);const docs=document.createElement('section');docs.className='document-panel';const heading=document.createElement('h3');heading.textContent='Technical drawings & files';const help=document.createElement('p');help.textContent='Attach PDF, PNG or JPEG drawings (maximum 10 MB). Files stay private to your account and are only available to FabriTrack admin for review.';const actions=document.createElement('div');actions.className='document-actions';const input=document.createElement('input');input.type='file';input.accept='.pdf,.png,.jpg,.jpeg,application/pdf,image/png,image/jpeg';input.setAttribute('aria-label','Choose enquiry drawing');const upload=document.createElement('button');upload.type='button';upload.textContent='Upload drawing';const statusLine=document.createElement('span');statusLine.className='document-message';statusLine.setAttribute('role','status');const list=document.createElement('div');list.className='document-items';actions.append(input,upload);docs.append(heading,help,actions,statusLine,list);article.append(docs);box.append(article);upload.addEventListener('click',()=>uploadEnquiryDrawing(item.id,input,statusLine,list,upload));loadEnquiryDrawings(item.id,list,statusLine);});}catch(e){box.textContent=e.message;}}
async function loadEnquiryDrawings(enquiryId,list,statusLine){try{const items=await api('/api/customer/enquiries/'+enquiryId+'/documents');renderEnquiryDrawings(enquiryId,items,list,statusLine);}catch(e){list.textContent=e.message.includes('404')?'Private drawing storage is not enabled on this server yet.':e.message;}}
function renderEnquiryDrawings(enquiryId,items,list,statusLine){list.replaceChildren();if(!items.length){list.textContent='No drawings uploaded yet.';return;}items.forEach(item=>{const row=document.createElement('div'),name=document.createElement('strong'),download=document.createElement('button');row.className='document-item';name.textContent=item.fileName+' · '+Math.ceil(item.sizeBytes/1024)+' KB';download.type='button';download.className='document-download';download.textContent='Download';download.addEventListener('click',async()=>{download.disabled=true;try{const result=await api('/api/customer/enquiries/'+enquiryId+'/documents/'+item.documentId+'/download-url',{method:'POST'});window.location.assign(result.downloadUrl);}catch(e){message(statusLine,e.message,true);}finally{download.disabled=false;}});row.append(name,download);list.append(row);});}
async function uploadEnquiryDrawing(enquiryId,input,statusLine,list,button){const file=input.files&&input.files[0];if(!file){message(statusLine,'Choose a drawing file first.',true);return;}if(!['application/pdf','image/png','image/jpeg'].includes(file.type)){message(statusLine,'Only PDF, PNG and JPEG drawings are supported.',true);return;}if(file.size<1||file.size>10*1024*1024){message(statusLine,'Drawing size must be between 1 byte and 10 MB.',true);return;}button.disabled=true;try{message(statusLine,'Preparing secure upload…');const signed=await api('/api/customer/enquiries/'+enquiryId+'/documents/upload-url',{method:'POST',body:JSON.stringify({fileName:file.name,contentType:file.type,sizeBytes:file.size})});const uploaded=await fetch(signed.uploadUrl,{method:'PUT',headers:signed.requiredHeaders,body:file,mode:'cors',credentials:'omit'});if(!uploaded.ok)throw new Error('Drawing upload failed ('+uploaded.status+'). Please retry.');message(statusLine,'Verifying drawing…');await api('/api/customer/enquiries/'+enquiryId+'/documents/'+signed.documentId+'/complete',{method:'POST'});message(statusLine,'Drawing uploaded and verified. FabriTrack admin can now review it.');input.value='';await loadEnquiryDrawings(enquiryId,list,statusLine);}catch(e){message(statusLine,e.message,true);}finally{button.disabled=false;}}
document.getElementById('profileForm').addEventListener('submit',async e=>{e.preventDefault();try{const updated=await api('/api/customer/profile',{method:'PUT',body:JSON.stringify(formData(e.currentTarget))});document.getElementById('customerName').textContent=updated.fullName;message(document.getElementById('profileMessage'),'Profile updated successfully.');}catch(err){message(document.getElementById('profileMessage'),err.message,true);}});
async function loadProjects(){const box=document.getElementById('myProjects'),updatesBox=document.getElementById('myProjectUpdates'),feedbackSelect=document.getElementById('feedbackProject');try{const items=await api('/api/customer/projects');box.replaceChildren();updatesBox.replaceChildren();feedbackSelect.replaceChildren(new Option('Select a completed project',''));if(!items.length){box.textContent='No projects linked to your account yet.';updatesBox.textContent='Project updates will appear here after your agency links a project.';return;}items.forEach(item=>{const article=document.createElement('article');const title=document.createElement('strong');title.textContent=item.projectName;const status=document.createElement('span');status.className='customer-status';status.textContent=item.status||'PLANNING';const details=document.createElement('p');details.textContent=(item.workType||'Fabrication')+' · '+(item.location||'Location pending')+' · Target: '+(item.targetDate||'To be confirmed')+' · Delivery: '+(item.deliveryStatus||'NOT_SCHEDULED');article.append(title,status,details);const docs=document.createElement('section');docs.className='document-panel';const docsTitle=document.createElement('h3');docsTitle.textContent='Project drawings & documents';const docsHelp=document.createElement('p');docsHelp.textContent='Upload PDF, PNG or JPEG files (maximum 10 MB). Files are private to your account.';const actions=document.createElement('div');actions.className='document-actions';const input=document.createElement('input');input.type='file';input.accept='.pdf,.png,.jpg,.jpeg,application/pdf,image/png,image/jpeg';input.setAttribute('aria-label','Choose project drawing or document');const upload=document.createElement('button');upload.type='button';upload.textContent='Upload document';const statusLine=document.createElement('span');statusLine.className='document-message';statusLine.setAttribute('role','status');const list=document.createElement('div');list.className='document-items';actions.append(input,upload);docs.append(docsTitle,docsHelp,actions,statusLine,list);article.append(docs);box.append(article);upload.addEventListener('click',()=>uploadProjectDocument(item.id,input,statusLine,list,upload));loadProjectDocuments(item.id,list,statusLine);if(String(item.status).toUpperCase()==='COMPLETED')feedbackSelect.add(new Option(item.projectName+' (#'+item.id+')',String(item.id)));});const timelines=await Promise.all(items.map(async item=>({project:item,updates:await api('/api/customer/projects/'+item.id+'/updates')})));let any=false;timelines.forEach(({project,updates})=>updates.forEach(update=>{any=true;const article=document.createElement('article'),title=document.createElement('strong'),detail=document.createElement('p');title.textContent=project.projectName+' · '+(update.status||'Update');detail.textContent=update.message+' · '+(update.createdAt||'');article.append(title,detail);if(update.photoUrl){const link=document.createElement('a');link.href=update.photoUrl;link.target='_blank';link.rel='noopener noreferrer';link.textContent='View site photo';article.append(link);}updatesBox.append(article);}));if(!any)updatesBox.textContent='No progress updates yet. New updates and site-photo links from the agency will appear here.';}catch(e){box.textContent=e.message;updatesBox.textContent=e.message;}}
async function loadProjectDocuments(projectId,list,statusLine){try{const items=await api('/api/customer/projects/'+projectId+'/documents');renderProjectDocuments(projectId,items,list,statusLine);}catch(e){list.textContent=e.message.includes('404')?'Private document storage is not enabled on this server yet.':e.message;}}
function renderProjectDocuments(projectId,items,list,statusLine){list.replaceChildren();if(!items.length){list.textContent='No documents uploaded yet.';return;}items.forEach(item=>{const row=document.createElement('div'),name=document.createElement('strong'),download=document.createElement('button');row.className='document-item';name.textContent=item.fileName+' · '+formatDocumentSize(item.sizeBytes);download.type='button';download.className='document-download';download.textContent='Download';download.addEventListener('click',async()=>{download.disabled=true;try{const result=await api('/api/customer/projects/'+projectId+'/documents/'+item.documentId+'/download-url',{method:'POST'});window.location.assign(result.downloadUrl);}catch(e){message(statusLine,e.message,true);}finally{download.disabled=false;}});row.append(name,download);list.append(row);});}
function formatDocumentSize(bytes){if(bytes<1024)return bytes+' B';if(bytes<1024*1024)return (bytes/1024).toFixed(1)+' KB';return (bytes/1024/1024).toFixed(2)+' MB';}
async function uploadProjectDocument(projectId,input,statusLine,list,button){const file=input.files&&input.files[0];if(!file){message(statusLine,'Please choose a PDF, PNG or JPEG file.',true);return;}const allowed=['application/pdf','image/png','image/jpeg'];if(!allowed.includes(file.type)){message(statusLine,'Only PDF, PNG and JPEG files are supported.',true);return;}if(file.size<1||file.size>10*1024*1024){message(statusLine,'File size must be between 1 byte and 10 MB.',true);return;}button.disabled=true;try{message(statusLine,'Preparing secure upload…');const signed=await api('/api/customer/projects/'+projectId+'/documents/upload-url',{method:'POST',body:JSON.stringify({fileName:file.name,contentType:file.type,sizeBytes:file.size})});const uploaded=await fetch(signed.uploadUrl,{method:'PUT',headers:signed.requiredHeaders,body:file,mode:'cors',credentials:'omit'});if(!uploaded.ok)throw new Error('File upload failed ('+uploaded.status+'). Please retry.');message(statusLine,'Verifying uploaded file…');await api('/api/customer/projects/'+projectId+'/documents/'+signed.documentId+'/complete',{method:'POST'});message(statusLine,'Document uploaded and verified successfully.');input.value='';await loadProjectDocuments(projectId,list,statusLine);}catch(e){message(statusLine,e.message,true);}finally{button.disabled=false;}}
async function loadPayments(){
 const box=document.getElementById('myPayments');
 try{
  const items=await api('/api/customer/payments');box.replaceChildren();
  if(!items.length){box.textContent='No quotations or payment records are linked to your account yet.';return;}
  const money=value=>'₹'+Number(value||0).toLocaleString('en-IN',{minimumFractionDigits:2,maximumFractionDigits:2});
  items.forEach(item=>{
   const article=document.createElement('article'),title=document.createElement('strong'),summary=document.createElement('p');
   title.textContent='Quotation #'+item.quotationId+' · '+(item.workDescription||'Fabrication work');
   summary.textContent='Total: '+money(item.totalAmount)+' · Paid: '+money(item.paidAmount)+' · Balance: '+money(item.outstandingAmount);
   article.append(title,summary);
   (item.payments||[]).forEach(payment=>{
    const line=document.createElement('p');line.textContent=money(payment.amount)+' received via '+payment.method+' · '+(payment.paidAt||'Date not available')+(payment.reference?' · Ref: '+payment.reference:'');article.append(line);
   });
   box.append(article);
  });
 }catch(e){box.textContent=e.message;}
}

async function decideQuotation(quotationId,decision,button,article){
 const actionLabel=decision==='APPROVED'?'approve':'reject';
 if(!window.confirm('Are you sure you want to '+actionLabel+' quotation #'+quotationId+'?'))return;
 const actions=article.querySelectorAll('button[data-quotation-action]');
 actions.forEach(action=>{action.disabled=true;});
 let feedback=article.querySelector('.quotation-decision-message');
 if(!feedback){feedback=document.createElement('p');feedback.className='quotation-decision-message';feedback.setAttribute('role','status');article.append(feedback);}
 feedback.textContent='Submitting your decision…';
 try{
  await api('/api/customer/quotations/'+quotationId+'/decision',{method:'POST',body:JSON.stringify({decision})});
  feedback.textContent='Quotation '+decision.toLowerCase()+' successfully.';
  await loadQuotations();
 }catch(error){
  feedback.textContent=error.message||'Your decision could not be saved. Please refresh and try again.';
  feedback.classList.add('customer-error');
  actions.forEach(action=>{action.disabled=false;});
 }
}
async function loadQuotations(){
 const box=document.getElementById('myQuotations');
 try{
  const items=await api('/api/customer/quotations');
  box.replaceChildren();
  if(!items.length){box.textContent='No quotations linked to your account yet.';return;}
  items.sort((a,b)=>{
   const enquiryOrder=Number(a.enquiryId||0)-Number(b.enquiryId||0);
   return enquiryOrder||Number(a.totalAmount||0)-Number(b.totalAmount||0);
  });
  items.forEach(item=>{
   const article=document.createElement('article');
   const title=document.createElement('strong');
   title.textContent='Quotation #'+item.id+' · '+(item.workDescription||'Fabrication work');
   const status=document.createElement('span');
   status.className='customer-status';
   status.textContent=item.status||'DRAFT';
   const details=document.createElement('p');
   const vendor=item.supplierName?'Vendor: '+item.supplierName+' · ':'';
   const lead=item.leadTimeDays===null||item.leadTimeDays===undefined?'Lead time not specified':'Lead time: '+item.leadTimeDays+' days';
   const validity=item.validUntil?' · Valid until: '+item.validUntil:'';
   details.textContent=vendor+'Qty '+item.quantity+' · Rate ₹'+item.unitRate+' · Total ₹'+item.totalAmount+' · '+lead+validity+(item.enquiryId?' · Enquiry #'+item.enquiryId:'');
   const pdf=document.createElement('a');
   pdf.href='/api/customer/quotations/'+encodeURIComponent(item.id)+'/pdf';
   pdf.textContent='Download PDF';
   pdf.className='small-btn';
   article.append(title,status,details,pdf);
   if(String(item.status||'').toUpperCase()==='SENT'){
    const actions=document.createElement('div');
    actions.className='quotation-actions';
    const approve=document.createElement('button');
    approve.type='button';approve.textContent='Approve quotation';
    approve.dataset.quotationAction='approve';
    const reject=document.createElement('button');
    reject.type='button';reject.textContent='Reject quotation';
    reject.dataset.quotationAction='reject';
    approve.addEventListener('click',()=>decideQuotation(item.id,'APPROVED',approve,article));
    reject.addEventListener('click',()=>decideQuotation(item.id,'REJECTED',reject,article));
    actions.append(approve,reject);
    article.append(actions);
   }
   box.append(article);
  });
 }catch(error){box.textContent=error.message||'Quotations could not be loaded. Please refresh the page.';}
}
document.getElementById('feedbackForm').addEventListener('submit',async e=>{e.preventDefault();const form=e.currentTarget;const target=document.getElementById('feedbackMessage');try{const data=formData(form);data.projectId=Number(data.projectId);data.rating=Number(data.rating);await api('/api/customer/feedback',{method:'POST',body:JSON.stringify(data)});form.reset();message(target,'Thank you. Your feedback was submitted.');}catch(err){message(target,err.message,true);}});
document.getElementById('loginForm').addEventListener('submit',async e=>{e.preventDefault();try{await api('/api/customer/login',{method:'POST',body:JSON.stringify(formData(e.currentTarget))});await loadPortal();}catch(err){message(authMessage,err.message,true);}});
document.getElementById('registerForm').addEventListener('submit',async e=>{e.preventDefault();try{await api('/api/customer/register',{method:'POST',body:JSON.stringify(formData(e.currentTarget))});await loadPortal();}catch(err){message(authMessage,err.message,true);}});
document.getElementById('customerEnquiryForm').addEventListener('submit',async e=>{e.preventDefault();const form=e.currentTarget;const target=document.getElementById('enquiryMessage');try{const data=formData(form);data.quantity=Number(data.quantity);data.installationRequired=data.installationRequired==='true';await api('/api/customer/enquiries',{method:'POST',body:JSON.stringify(data)});form.reset();message(target,'Enquiry submitted successfully.');await loadEnquiries();}catch(err){message(target,err.message,true);}});
document.getElementById('logoutButton').addEventListener('click',async()=>{try{await api('/api/customer/logout',{method:'POST'});}finally{portal.classList.add('customer-hidden');authCard.classList.remove('customer-hidden');}});
loadPortal().catch(()=>{authCard.classList.remove('customer-hidden');portal.classList.add('customer-hidden');});
