const form=document.getElementById('publicEnquiry');
const message=document.getElementById('formMessage');
document.getElementById('year').textContent=new Date().getFullYear();
const enquiryParams=new URLSearchParams(window.location.search);
const requestedWorkType=enquiryParams.get('workType');
const requestedLocation=enquiryParams.get('location');
if(form && requestedWorkType){
 const workTypeField=form.elements.workType;
 if(workTypeField && Array.from(workTypeField.options).some(option=>option.value===requestedWorkType)){
  workTypeField.value=requestedWorkType;
 }
}
if(form && requestedLocation && form.elements.location && !form.elements.location.value){
 form.elements.location.value=requestedLocation.slice(0,180);
}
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


/* Premium motion: reveal-on-scroll, staggered entrances and reading progress. */
(function initFabriTrackMotion(){
 const reduceMotion=window.matchMedia&&window.matchMedia('(prefers-reduced-motion: reduce)').matches;
 const root=document.documentElement;
 if(reduceMotion)return;
 const progress=document.createElement('div');
 progress.className='motion-progress';
 progress.setAttribute('aria-hidden','true');
 document.body.prepend(progress);
 let ticking=false;
 const updateProgress=()=>{
  const maxScroll=root.scrollHeight-window.innerHeight;
  const amount=maxScroll>0?Math.min(1,Math.max(0,window.scrollY/maxScroll)):0;
  progress.style.transform='scaleX('+amount+')';
  ticking=false;
 };
 window.addEventListener('scroll',()=>{if(!ticking){window.requestAnimationFrame(updateProgress);ticking=true;}},{passive:true});
 window.addEventListener('resize',updateProgress,{passive:true});
 updateProgress();
 if(!('IntersectionObserver' in window))return;
 const targets=document.querySelectorAll(
  '.section-intro,.service-card,.partner-heading,.partner-cards article,.partner-cta,.partner-form-wrap,.workflow-heading,.steps article,.about-visual,.about-copy,.enquiry-copy,.enquiry-form-wrap,#share-fabritrack .section-intro,#instagram-fabritrack .section-intro'
 );
 targets.forEach((element,index)=>{
  element.classList.add('motion-reveal');
  if(element.matches('.service-card,.partner-cards article,.steps article')){
   const siblings=Array.from(element.parentElement.children);
   element.style.setProperty('--motion-delay',(siblings.indexOf(element)%4)*95+'ms');
  }
 });
 root.classList.add('motion-ready');
 const observer=new IntersectionObserver((entries,instance)=>{
  entries.forEach(entry=>{
   if(entry.isIntersecting){
    entry.target.classList.add('is-visible');
    instance.unobserve(entry.target);
   }
  });
 },{threshold:.12,rootMargin:'0px 0px -45px 0px'});
 targets.forEach(element=>observer.observe(element));
})();
