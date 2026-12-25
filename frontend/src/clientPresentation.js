import pptxgen from 'pptxgenjs';

const C = { navy: '101D33', ink: '16273E', gold: 'E9A83E', teal: '3F8F83', pale: 'F5F7FA', muted: '68778B', white: 'FFFFFF', line: 'E0E7EF' };

function addBase(slide, section, number) {
  slide.background = { color: C.white };
  slide.addText('FABRITRACK', { x: 0.55, y: 0.28, w: 2.1, h: 0.3, fontFace: 'Aptos', fontSize: 11, bold: true, color: C.gold, margin: 0 });
  slide.addText(section.toUpperCase(), { x: 9, y: 0.3, w: 3.7, h: 0.25, fontSize: 8, bold: true, color: C.muted, align: 'right', margin: 0 });
  slide.addShape('line', { x: 0.55, y: 0.78, w: 12.2, h: 0, line: { color: C.line, width: 1 } });
  slide.addText(String(number).padStart(2, '0'), { x: 12.1, y: 7.08, w: 0.5, h: 0.2, fontSize: 8, color: C.muted, align: 'right', margin: 0 });
}
function title(slide, heading, sub) {
  slide.addText(heading, { x: 0.75, y: 1.05, w: 11.8, h: 0.65, fontFace: 'Aptos Display', fontSize: 28, bold: true, color: C.navy, margin: 0, breakLine: false });
  if (sub) slide.addText(sub, { x: 0.78, y: 1.78, w: 11.4, h: 0.55, fontSize: 12, color: C.muted, margin: 0 });
}
function card(slide, x, y, w, h, heading, body, accent = C.gold) {
  slide.addShape('roundRect', { x, y, w, h, rectRadius: 0.08, fill: { color: C.pale }, line: { color: C.line, width: 1 } });
  slide.addShape('rect', { x, y, w: 0.07, h, fill: { color: accent }, line: { color: accent } });
  slide.addText(heading, { x: x + 0.22, y: y + 0.18, w: w - 0.4, h: 0.32, fontSize: 14, bold: true, color: C.navy, margin: 0 });
  slide.addText(body, { x: x + 0.22, y: y + 0.62, w: w - 0.42, h: h - 0.75, fontSize: 10, color: C.muted, valign: 'top', breakLine: false, margin: 0.02 });
}
function addStandard(pptx, section, num, heading, sub) {
  const slide = pptx.addSlide(); addBase(slide, section, num); title(slide, heading, sub); return slide;
}

export async function downloadClientPresentation() {
  const pptx = new pptxgen();
  pptx.layout = 'LAYOUT_WIDE';
  pptx.author = 'FabriTrack';
  pptx.subject = 'Client overview and product capabilities';
  pptx.title = 'FabriTrack | Client Presentation';
  pptx.company = 'FabriTrack';
  pptx.lang = 'en-IN';
  pptx.theme = { headFontFace: 'Aptos Display', bodyFontFace: 'Aptos', lang: 'en-IN' };

  let s = pptx.addSlide();
  s.background = { color: C.navy };
  s.addShape('rect', { x: 8.7, y: 0, w: 4.63, h: 7.5, fill: { color: C.ink }, line: { color: C.ink } });
  s.addText('FABRITRACK', { x: 0.8, y: 0.75, w: 3.2, h: 0.4, fontSize: 15, bold: true, color: C.gold, margin: 0 });
  s.addText('Fabrication work,\\norganised from enquiry\\nto delivery.', { x: 0.8, y: 1.8, w: 7.4, h: 2.25, fontFace: 'Aptos Display', fontSize: 34, bold: true, color: C.white, margin: 0 });
  s.addText('A connected digital workspace for customer enquiries,\\nquotations, project coordination and workshop partnerships.', { x: 0.85, y: 4.45, w: 7.1, h: 0.9, fontSize: 15, color: 'CDD7E4', margin: 0 });
  s.addText('CLIENT OVERVIEW  |  DECEMBER 2026', { x: 0.85, y: 6.75, w: 5.4, h: 0.3, fontSize: 9, bold: true, color: C.gold, margin: 0 });
  [['01','ENQUIRY'],['02','ESTIMATE'],['03','PROJECT'],['04','DELIVERY']].forEach(([n,t],i) => {
    const y=1.45+i*1.22; s.addShape('ellipse',{x:9.25,y,w:0.62,h:0.62,fill:{color:C.gold},line:{color:C.gold}});
    s.addText(n,{x:9.25,y:y+0.18,w:0.62,h:0.2,fontSize:9,bold:true,color:C.navy,align:'center',margin:0});
    s.addText(t,{x:10.15,y:y+0.14,w:2.3,h:0.3,fontSize:13,bold:true,color:C.white,margin:0});
  });

  s=addStandard(pptx,'Overview',2,'One workspace for fabrication operations','FabriTrack brings customer-facing enquiry capture together with practical internal coordination tools.');
  card(s,.75,2.65,3.75,2.35,'CUSTOMER EXPERIENCE','Customers can submit structured fabrication requirements and access their own portal for available enquiries, quotations and project updates.');
  card(s,4.78,2.65,3.75,2.35,'TEAM WORKSPACE','Administrators can manage enquiries, workers, projects, quotations, updates and business summaries through protected workflows.',C.teal);
  card(s,8.8,2.65,3.75,2.35,'CONNECTED JOURNEY','A clearer path from the first requirement through estimate discussions, project coordination and delivery follow-up.');
  s.addText('Positioning: a practical workflow platform — not a replacement for engineering judgement, site measurement or commercial approval.',{x:.85,y:5.55,w:11.7,h:.55,fontSize:11,color:C.muted,margin:0});

  s=addStandard(pptx,'Business context',3,'The coordination challenge','Fabrication businesses often manage customer requirements across calls, messages, spreadsheets and paper records.');
  [['Scattered information','Project dimensions, material and location details can be spread across messages and documents.'],['Slow follow-up','Teams may need to search multiple places to understand enquiry status and next actions.'],['Limited visibility','Customers and internal teams may not have one shared view of quotations and project progress.'],['Manual estimation','Repeated calculations and inconsistent inputs can make early estimates harder to compare.']].forEach(([h,b],i)=>card(s,.8+(i%2)*6.1,2.45+Math.floor(i/2)*1.65,5.7,1.35,h,b,i%2?C.teal:C.gold));

  s=addStandard(pptx,'Workflow',4,'A clear journey from enquiry to delivery','The platform structures key information and gives teams a consistent place to coordinate.');
  [['01','CAPTURE','Work type, material, quantity, dimensions and location.'],['02','REVIEW','Team reviews scope and discusses quotation details.'],['03','COORDINATE','Manage project records, workers and progress updates.'],['04','FOLLOW UP','Share available updates and collect customer feedback.']].forEach(([n,h,b],i)=>{
    const x=.75+i*3.15;s.addShape('ellipse',{x:x+.85,y:2.55,w:.8,h:.8,fill:{color:i%2?C.teal:C.gold},line:{color:i%2?C.teal:C.gold}});
    s.addText(n,{x:x+.85,y:2.8,w:.8,h:.2,fontSize:14,bold:true,color:C.navy,align:'center',margin:0});
    s.addText(h,{x:x+.1,y:3.6,w:2.3,h:.3,fontSize:13,bold:true,color:C.navy,align:'center',margin:0});
    s.addText(b,{x:x,y:4.08,w:2.5,h:.9,fontSize:10,color:C.muted,align:'center',margin:0.02});
    if(i<3)s.addText('→',{x:x+2.3,y:2.77,w:.5,h:.3,fontSize:22,bold:true,color:C.teal,margin:0});
  });

  s=addStandard(pptx,'Capabilities',5,'Core capabilities','Feature availability depends on account permissions and production configuration.');
  [['Enquiries','Structured customer enquiry capture and follow-up.'],['Customers','Customer registration, sign-in and customer-scoped portal records.'],['Quotations','Quotation workflows and PDF record generation.'],['Projects','Project records, dependencies, progress updates and feedback.'],['Workforce','Worker records and project coordination.'],['Insights','Admin summaries and status breakdowns.']].forEach(([h,b],i)=>card(s,.8+(i%3)*4.15,2.35+Math.floor(i/3)*1.75,3.75,1.45,h,b,i%2?C.teal:C.gold));

  s=addStandard(pptx,'Estimation',6,'Support clearer estimate discussions','The public smart estimator helps users model an indicative fabrication estimate using their own inputs.');
  card(s,.85,2.55,3.7,2.2,'MATERIAL INPUTS','Weight and material rate form the starting point for the estimate.');
  card(s,4.82,2.55,3.7,2.2,'COST COMPONENTS','Labour, overhead and margin can be included as separate inputs.',C.teal);
  card(s,8.78,2.55,3.7,2.2,'TAX & TOTAL','GST is included in the indicative total for discussion.');
  s.addText('Important: this is an indicative calculator, not a binding quotation. Final price requires confirmed drawings, measurements, material grade, scope and commercial approval.',{x:.95,y:5.2,w:11.4,h:.75,fontSize:11,color:C.muted,margin:0});

  s=addStandard(pptx,'Technology',7,'Modern application architecture','The current application combines a responsive frontend with a Java backend and automated build checks.');
  card(s,.85,2.5,3.65,2,'FRONTEND','React 18 and Vite provide the responsive customer-facing web experience.');
  card(s,4.85,2.5,3.65,2,'BACKEND','Java 17, Spring Boot, Spring Security and Spring Data JPA power application workflows.',C.teal);
  card(s,8.85,2.5,3.65,2,'DELIVERY','Docker-based build and GitHub Actions CI checks support repeatable delivery.');
  s.addText('Hosted on Render. PostgreSQL driver and database instance are available; production application connectivity still needs final configuration and verification.',{x:.95,y:5,w:11.35,h:.75,fontSize:11,bold:true,color:C.navy,margin:0});

  s=addStandard(pptx,'Security & controls',8,'Security-conscious design','The application includes controls intended to protect customer and administrative workflows.');
  [['Protected admin area','Administrative routes and APIs are guarded by Spring Security.'],['Customer data scope','Relevant customer portal records are scoped to the authenticated customer.'],['Server-side validation','Enquiry inputs are validated on the backend.'],['Secure handover','Secrets, OAuth configuration, backups and access ownership must be reviewed before commercial launch.']].forEach(([h,b],i)=>{
    const y=2.35+i*.92;s.addText('✓',{x:.95,y,w:.35,h:.3,fontSize:17,bold:true,color:C.teal,margin:0});
    s.addText(h,{x:1.45,y,w:2.6,h:.3,fontSize:13,bold:true,color:C.navy,margin:0});
    s.addText(b,{x:4,y,w:8.1,h:.45,fontSize:10,color:C.muted,margin:0});
  });

  s=pptx.addSlide();s.background={color:C.navy};
  s.addText('FABRITRACK',{x:.55,y:.28,w:2.1,h:.3,fontSize:11,bold:true,color:C.gold,margin:0});
  s.addText('TRANSPARENT DELIVERY STATUS',{x:9,y:.3,w:3.7,h:.25,fontSize:8,bold:true,color:'CDD7E4',align:'right',margin:0});
  s.addText('Transparent delivery status',{x:.8,y:1.2,w:11.5,h:.7,fontFace:'Aptos Display',fontSize:29,bold:true,color:C.white,margin:0});
  s.addText('Verified deployment progress — with remaining production checks clearly identified.',{x:.85,y:2,w:11.5,h:.45,fontSize:12,color:'CAD6E5',margin:0});
  [['LIVE DEPLOYMENT','Latest Render deployment reports LIVE; application startup completed.'],['CI CHECKS','Reviewed GitHub Actions CI and backend build checks completed successfully.'],['DATABASE CUTOVER','Pending: production app currently starts with H2 in-memory fallback; PostgreSQL connection must be configured and verified.'],['GO-LIVE CHECKLIST','Pending: authenticated browser journeys, backup/restore, OAuth and operational handover checks.']].forEach(([h,b],i)=>{
    const y=2.7+i*.88;s.addText(h,{x:.95,y,w:2.5,h:.3,fontSize:10,bold:true,color:C.gold,margin:0});
    s.addText(b,{x:3.25,y,w:8.9,h:.48,fontSize:10,color:C.white,margin:0});
  });
  s.addText('No claim of full production readiness, security certification or guaranteed uptime is made.',{x:.95,y:6.4,w:11.3,h:.35,fontSize:9,color:'CAD6E5',margin:0});

  s=addStandard(pptx,'Business value',10,'What the platform can help improve','The value comes from better structure, clearer records and more consistent coordination.');
  card(s,.85,2.5,3.65,2,'LESS FRAGMENTATION','Bring enquiry details and project records into a shared workflow.');
  card(s,4.85,2.5,3.65,2,'BETTER VISIBILITY','Make available quotation and project updates easier to find.',C.teal);
  card(s,8.85,2.5,3.65,2,'CONSISTENT INPUTS','Capture important requirement details in a repeatable format.');
  s.addText('Benefits depend on adoption, accurate data entry, agreed processes and completion of production readiness work.',{x:.95,y:5.15,w:11.2,h:.55,fontSize:11,color:C.muted,margin:0});

  s=addStandard(pptx,'Implementation plan',11,'A staged path to client rollout','Agree the scope first, then validate each stage with the client team.');
  [['PHASE 1','Discovery & configuration','Confirm users, roles, workflows, quotation rules and required fields.'],['PHASE 2','Production readiness','Configure PostgreSQL, secrets, OAuth, backup/restore and monitoring.'],['PHASE 3','User acceptance testing','Run admin and customer scenarios with agreed sample data.'],['PHASE 4','Training & handover','Train users, document support ownership and agree maintenance terms.']].forEach(([n,h,b],i)=>{
    const y=2.25+i*.93;s.addText(n,{x:.95,y,w:1.5,h:.3,fontSize:10,bold:true,color:C.gold,margin:0});
    s.addText(h,{x:2.5,y,w:3.2,h:.32,fontSize:13,bold:true,color:C.navy,margin:0});
    s.addText(b,{x:5.7,y,w:6.3,h:.45,fontSize:10,color:C.muted,margin:0});
  });

  s=pptx.addSlide();s.background={color:C.navy};
  s.addText('LET’S BUILD A CLEARER WORKFLOW',{x:.85,y:.9,w:6.5,h:.35,fontSize:11,bold:true,color:C.gold,margin:0});
  s.addText('Bring your fabrication\\noperations together.',{x:.85,y:1.65,w:8.3,h:1.55,fontFace:'Aptos Display',fontSize:34,bold:true,color:C.white,margin:0});
  s.addText('Next step: a guided product demo and a discovery discussion\\nbased on your workshop’s real process.',{x:.9,y:3.75,w:8.4,h:.85,fontSize:15,color:'CDD7E4',margin:0});
  s.addText('FabriTrack',{x:.9,y:5.75,w:3,h:.45,fontSize:22,bold:true,color:C.gold,margin:0});
  s.addText('Live website: https://fabritrack-jabu.onrender.com',{x:.9,y:6.35,w:7.8,h:.35,fontSize:10,color:C.white,margin:0});
  s.addText('Thank you',{x:9.5,y:5.9,w:2.4,h:.55,fontSize:21,bold:true,color:C.white,align:'right',margin:0});

  await pptx.writeFile({ fileName: 'FabriTrack_Client_Presentation.pptx' });
}
