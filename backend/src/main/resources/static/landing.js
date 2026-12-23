const form=document.getElementById('publicEnquiry');
const message=document.getElementById('formMessage');
document.getElementById('year').textContent=new Date().getFullYear();
let csrfToken='';
async function getCsrf(){const response=await fetch('/csrf',{credentials:'same-origin'});if(!response.ok)throw new Error('Could not start a secure form session. Refresh and try again.');const data=await response.json();csrfToken=data.token||'';if(!csrfToken)throw new Error('Security token unavailable. Refresh and try again.')}
form.addEventListener('submit',async event=>{
 event.preventDefault();
 if(form.elements.website.value)return;
 const button=form.querySelector('button[type=submit]');button.disabled=true;button.innerHTML='Sending enquiry…';
 message.className='form-message';message.textContent='Sending your enquiry securely…';
 try{
  if(!csrfToken)await getCsrf();
  const data=Object.fromEntries(new FormData(form).entries());delete data.website;
  data.quantity=Number(data.quantity);data.installationRequired=false;
  const response=await fetch('/api/enquiries',{method:'POST',credentials:'same-origin',headers:{'Content-Type':'application/json','X-XSRF-TOKEN':csrfToken},body:JSON.stringify(data)});
  if(!response.ok){let detail='Please check your details and try again.';try{const body=await response.json();detail=body.message||detail}catch{}throw new Error(detail)}
  form.reset();message.className='form-message success';message.textContent='Thank you! Your enquiry has been received. The FabriTrack team can now follow up with you.';
 }catch(error){message.className='form-message error';message.textContent=error.message||'Unable to send your enquiry. Please try again.';csrfToken='';}
 finally{button.disabled=false;button.innerHTML='Send project enquiry <span>→</span>';}
});
const partnerForm=document.getElementById('partnerEnquiry');
if(partnerForm){
 const partnerMessage=document.getElementById('partnerMessage');
 partnerForm.addEventListener('submit',async event=>{
  event.preventDefault();
  if(partnerForm.elements.website.value)return;
  const button=partnerForm.querySelector('button[type="submit"]');
  button.disabled=true;button.textContent='Sending request…';
  partnerMessage.className='form-message';partnerMessage.textContent='Sending your partner request securely…';
  try{
   if(!csrfToken)await getCsrf();
   const fields=Object.fromEntries(new FormData(partnerForm).entries());
   const payload={customerName:(fields.businessName+' — '+fields.contactName).slice(0,120),phone:fields.phone,workType:'Fabrication Partnership',material:'Other',quantity:1,location:fields.location,installationRequired:false,notes:('FABRITRACK PARTNER REQUEST | Specialities: '+fields.specialities+' | Workshop details: '+(fields.notes||'Not provided')).slice(0,1200)};
   const response=await fetch('/api/enquiries',{method:'POST',credentials:'same-origin',headers:{'Content-Type':'application/json','X-XSRF-TOKEN':csrfToken},body:JSON.stringify(payload)});
   if(!response.ok){let detail='Please check your details and try again.';try{const body=await response.json();detail=body.message||detail}catch{}throw new Error(detail)}
   partnerForm.reset();partnerMessage.className='form-message success';partnerMessage.textContent='Thank you! Your partner request has been received by the FabriTrack team.';
  }catch(error){partnerMessage.className='form-message error';partnerMessage.textContent=error.message||'Unable to send your request. Please try again.';csrfToken='';}
  finally{button.disabled=false;button.innerHTML='Send partner request <span>→</span>';}
 });
}
