import React, { useState } from 'react';
import EstimateCalculator from './EstimateCalculator';
import ProductDemo from './ProductDemo';

const API = '/api/enquiries';
const services = [
  { number: '01', icon: '▦', title: 'Fabrication Work', text: 'MS / SS fabrication, industrial sheds, gates, railings and structural steel projects.', image: 'https://images.unsplash.com/photo-1504917595217-d4dc5dde7a5b?auto=format&fit=crop&w=1100&q=82' },
  { number: '02', icon: '⌂', title: 'Furniture Work', text: 'Custom beds, sofas, tables, wardrobes and modular furniture for homes and businesses.', image: 'https://images.unsplash.com/photo-1555041469-a586c61ea9bc?auto=format&fit=crop&w=1100&q=82' },
  { number: '03', icon: '⌑', title: 'Interior & Style Work', text: 'Office and home interiors, workspace fit-outs, storage and modern design details.', image: 'https://images.unsplash.com/photo-1497366754035-f200968a6e72?auto=format&fit=crop&w=1100&q=82' },
  { number: '04', icon: '⚒', title: 'Custom Work', text: 'Made-to-order wood, metal and mixed-material solutions shaped around your idea.', image: 'https://images.unsplash.com/photo-1538688423619-a81d3f23454b?auto=format&fit=crop&w=1100&q=82' }
];

async function sendEnquiry(payload) {
  const csrfResponse = await fetch('/csrf', { credentials: 'same-origin' });
  if (!csrfResponse.ok) throw new Error('Secure form session could not start. Please refresh and try again.');
  const csrf = await csrfResponse.json();
  const response = await fetch(API, {
    method: 'POST',
    credentials: 'same-origin',
    headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': csrf.token },
    body: JSON.stringify(payload)
  });
  if (!response.ok) {
    let message = 'We could not send your request. Please check the details and try again.';
    try { const body = await response.json(); message = body.message || message; } catch {}
    throw new Error(message);
  }
}

function EnquiryForm({ partner = false }) {
  const [status, setStatus] = useState({ text: '', error: false });
  const [busy, setBusy] = useState(false);
  async function submit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    if (form.elements.website?.value) return;
    const values = Object.fromEntries(new FormData(form).entries());
    setBusy(true);
    setStatus({ text: 'Sending securely…', error: false });
    try {
      const payload = partner ? {
        customerName: (values.businessName + ' — ' + values.contactName).slice(0, 120),
        phone: values.phone,
        workType: 'Fabrication Partnership',
        material: 'Other',
        quantity: 1,
        location: values.location,
        installationRequired: false,
        notes: ('FABRITRACK PARTNER REQUEST | Specialities: ' + values.specialities + ' | Workshop details: ' + (values.notes || 'Not provided')).slice(0, 1200)
      } : {
        customerName: values.customerName,
        phone: values.phone,
        workType: values.workType,
        material: values.material,
        quantity: Number(values.quantity),
        dimensions: values.dimensions,
        location: values.location,
        installationRequired: values.installationRequired === 'true',
        notes: values.notes
      };
      await sendEnquiry(payload);
      form.reset();
      setStatus({ text: partner ? 'Thank you! Your partner request has been received.' : 'Thank you! Your project enquiry has been received. Our team can now follow up.', error: false });
    } catch (error) {
      setStatus({ text: error.message, error: true });
    } finally { setBusy(false); }
  }
  return <form className="lead-form" onSubmit={submit}>
    {partner ? <>
      <div className="field-grid">
        <label>Workshop / business name *<input name="businessName" required maxLength="120" placeholder="Your workshop name" /></label>
        <label>Contact person *<input name="contactName" required maxLength="120" placeholder="Your name" /></label>
        <label>Phone number *<input name="phone" type="tel" required inputMode="tel" pattern="[+0-9() -]{7,20}" maxLength="20" placeholder="Mobile number" /></label>
        <label>City / service location *<input name="location" required maxLength="180" placeholder="City or areas you serve" /></label>
      </div>
      <label>Fabrication specialities *<input name="specialities" required maxLength="300" placeholder="Industrial sheds, MS gates, railings…" /></label>
      <label>Workshop details<textarea name="notes" rows="3" maxLength="1000" placeholder="Capacity, experience and services" /></label>
    </> : <>
      <div className="field-grid">
        <label>Your name *<input name="customerName" required maxLength="120" autoComplete="name" placeholder="Name or company" /></label>
        <label>Phone number *<input name="phone" type="tel" required inputMode="tel" pattern="[+0-9() -]{7,20}" maxLength="20" autoComplete="tel" placeholder="Mobile number" /></label>
        <label>Work type *<select name="workType" required>{['Fabrication Work','Furniture Work','Interior & Style Work','Custom Work','Industrial Shed','MS Gate','SS Railing','Warehouse Rack','Steel Structure','Pipeline','Industrial Tank','Machine Fabrication','Custom Fabrication'].map(x => <option key={x}>{x}</option>)}</select></label>
        <label>Material<select name="material">{['MS','SS','GI','Aluminium','Other'].map(x => <option key={x}>{x}</option>)}</select></label>
        <label>Approx. quantity<input name="quantity" type="number" min="1" max="10000" defaultValue="1" required /></label>
        <label>Dimensions<input name="dimensions" maxLength="120" placeholder="e.g. 20 × 30 feet" /></label>
      </div>
      <label>Project location<input name="location" maxLength="180" placeholder="City / site location" /></label>
      <label>Installation<select name="installationRequired"><option value="true">Required</option><option value="false">Not required</option></select></label>
      <label>Tell us more<textarea name="notes" rows="3" maxLength="1200" placeholder="Drawing, finishing, delivery date or site details…" /></label>
    </>}
    <label className="honeypot" aria-hidden="true">Leave this empty<input name="website" tabIndex="-1" autoComplete="off" /></label>
    <button className="button button-gold submit-button" type="submit" disabled={busy}>{busy ? 'Sending…' : partner ? 'Send partner request' : 'Send project enquiry'} <span>↗</span></button>
    <p className={status.error ? 'form-status error' : 'form-status'} role="status" aria-live="polite">{status.text || (partner ? 'No subscription or commission is charged by submitting this request.' : 'We will use these details only to respond to your enquiry.')}</p>
  </form>;
}

function App() {
  const [menuOpen, setMenuOpen] = useState(false);
  const [copied, setCopied] = useState(false);
  async function copyLink() {
    try { await navigator.clipboard.writeText(window.location.origin); setCopied(true); }
    catch { setCopied(false); window.prompt('Copy the FabriTrack website link:', window.location.origin); }
  }
  if (window.location.pathname.replace(/\/+$/, '') === '/demo') return <ProductDemo />;
  return <>
    <header className="header">
      <a className="brand" href="/" aria-label="FabriTrack home"><span className="brand-mark">F</span>FabriTrack</a>
      <button className="menu-toggle" onClick={() => setMenuOpen(!menuOpen)} aria-expanded={menuOpen} aria-label="Toggle navigation">☰</button>
      <nav className={menuOpen ? 'nav nav-open' : 'nav'}>
        <a href="#services" onClick={() => setMenuOpen(false)}>Services</a><a href="#business-benefits" onClick={() => setMenuOpen(false)}>Benefits</a><a href="#estimator" onClick={() => setMenuOpen(false)}>Smart estimate</a><a href="#how-it-works" onClick={() => setMenuOpen(false)}>How it works</a><a href="/demo">Live demo</a><a href="#partners" onClick={() => setMenuOpen(false)}>For workshops</a><a href="/customer.html">Customer login</a><a className="button button-dark nav-cta" href="#enquiry" onClick={() => setMenuOpen(false)}>Get a quote <span>↗</span></a>
      </nav>
    </header>
    <main>
      <section className="hero">
        <div className="hero-copy">
          <p className="eyebrow eyebrow-light"><i /> FABRICATION WORK, BETTER ORGANISED</p>
          <h1>Build with precision.<br /><em>Move work forward.</em></h1>
          <p className="hero-lead">From custom metal fabrication to industrial projects, bring your requirements together with a clear enquiry, transparent quotation and organised project tracking.</p>
          <div className="hero-actions"><a className="button button-gold" href="#enquiry">Start your enquiry <span>→</span></a><a className="quiet-link" href="#services">Explore services ↓</a></div>
          <div className="proof"><span>✓</span><div><strong>One connected workflow</strong><small>Enquiry · Estimation · Project updates · Delivery</small></div></div>
        </div>
        <div className="hero-art">
          <div className="art-grid" /><img src="https://images.unsplash.com/photo-1769778674824-e69f58d7c55d?auto=format&fit=crop&w=1800&q=85" alt="Modern industrial architecture and fabrication facility" />
          <div className="art-tag"><i /> FABRICATION WORKSPACE</div>
          <div className="art-card"><small>YOUR PROJECT, ORGANISED</small><strong>Plan it.<br />Build it.<br />Deliver it.</strong><div className="bars"><i/><i/><i/><i/><i/><i/><i/></div></div>
        </div>
      </section>
      <div className="service-ribbon"><span>FABRITRACK SERVICES</span><b>Fabrication</b><i/><b>Furniture</b><i/><b>Interior & Style</b><i/><b>Custom Work</b></div>
      <section className="section" id="services">
        <div className="section-heading"><div><p className="eyebrow">WHAT WE HELP YOU BUILD</p><h2>Fabrication solutions<br />for real-world work.</h2></div><p>Share your scope, material and site details. Start with a clear requirement so the right team can understand the job.</p></div>
        <div className="service-grid">{services.map(item => <article className="service-card" key={item.number}><div className="service-image"><img src={item.image} alt={`${item.title} project examples by FabriTrack`} loading="lazy" /></div><div className="service-meta"><span>{item.number}</span><b>{item.icon}</b></div><h3>{item.title}</h3><p>{item.text}</p><a href="#enquiry">Discuss a project <span>↗</span></a></article>)}</div>
      </section>
      <section id="estimator" className="section estimate-section">
        <div className="section-heading">
          <div><p className="eyebrow">SMART QUOTATION ESTIMATOR</p><h2>Build a clearer cost estimate.</h2></div>
          <p>Enter your material weight and rates to calculate an indicative fabrication estimate with labour, overhead, margin and GST.</p>
        </div>
        <EstimateCalculator />
      </section>
      <section className="benefits-section" id="benefits">
        <div className="benefits-heading">
          <p className="eyebrow">FOR CUSTOMERS & FABRICATION PARTNERS</p>
          <h2>Why Choose FabriTrack?</h2>
          <p>A simpler digital way to share fabrication requirements, connect with workshops and keep project conversations organised.</p>
        </div>
        <div className="benefits-grid">
          <article className="benefit-card benefit-customer">
            <span className="benefit-kicker">FOR CUSTOMERS</span>
            <div className="benefit-symbol">⌕</div>
            <h3>Send Your Project Enquiry with Ease</h3>
            <p>Share your work type, material, dimensions, quantity and project location from home or office. Give the team the key details upfront.</p>
            <ul><li>Share project details in one simple form</li><li>Request a quotation for your requirements</li><li>Sign in to view enquiries linked to your account and available project updates</li></ul>
            <a href="#enquiry">Submit a Project Enquiry <span>↗</span></a>
          </article>
          <article className="benefit-card benefit-workshop">
            <span className="benefit-kicker">FOR FABRICATION BUSINESSES</span>
            <div className="benefit-symbol">↗</div>
            <h3>Bring Your Workshop to More Customers</h3>
            <p>Share your workshop capabilities, areas of expertise and service locations so relevant fabrication enquiries can be discussed with you.</p>
            <ul><li>Build your workshop's digital presence</li><li>Receive customer requirements in a structured format</li><li>Discuss partnership and commission terms in advance</li></ul>
            <a href="#partner-enquiry">Become a Fabrication Partner <span>↗</span></a>
          </article>
          <article className="benefit-card benefit-platform">
            <span className="benefit-kicker">ONE CONNECTED WORKFLOW</span>
            <div className="benefit-symbol">✓</div>
            <h3>Keep Important Project Details Together</h3>
            <p>Organise key information for enquiry follow-up, quotation discussions and project coordination in one place.</p>
            <ul><li>Keep a clear record of project requirements</li><li>Support better coordination with the team</li><li>Starting in Madhya Pradesh, with the ambition to reach more cities</li></ul>
            <a href="#how-it-works">See How FabriTrack Works <span>↗</span></a>
          </article>
        </div>
        <p className="benefits-note">Please note: quotations, project statuses and delivery updates appear in the portal only when shared by the relevant team. FabriTrack currently focuses on making enquiries and coordination easier.</p>
      </section>

      <section className="business-benefits-section" id="business-benefits">
        <div className="business-benefits-heading">
          <p className="eyebrow">BUSINESS BENEFITS</p>
          <h2>Run your fabrication business<br /><em>with greater clarity.</em></h2>
          <p>Bring everyday business information into one organised workspace. FabriTrack helps your team keep customer enquiries, quotations and project coordination easier to follow.</p>
        </div>
        <div className="business-benefits-grid">
          <article className="business-benefit-card">
            <span className="business-benefit-number">01</span><span className="business-benefit-icon">◎</span>
            <h3>One Place for Customer Records</h3>
            <p>Keep customer details and enquiry history organised so your team can follow up with the right information.</p>
          </article>
          <article className="business-benefit-card">
            <span className="business-benefit-number">02</span><span className="business-benefit-icon">▤</span>
            <h3>Clearer Quotations</h3>
            <p>Prepare and review estimates, manage quotation decisions and keep PDF quotation records available.</p>
          </article>
          <article className="business-benefit-card">
            <span className="business-benefit-number">03</span><span className="business-benefit-icon">⌁</span>
            <h3>Project Progress Visibility</h3>
            <p>Keep project information and shared progress updates together to make coordination easier.</p>
          </article>
          <article className="business-benefit-card">
            <span className="business-benefit-number">04</span><span className="business-benefit-icon">₹</span>
            <h3>Payment Follow-up</h3>
            <p>Review recorded payments and outstanding amounts against customer quotations.</p>
          </article>
          <article className="business-benefit-card">
            <span className="business-benefit-number">05</span><span className="business-benefit-icon">▥</span>
            <h3>Better Business Overview</h3>
            <p>Use dashboard information and reports to understand enquiries, projects and day-to-day work.</p>
          </article>
        </div>
        <p className="business-benefits-footnote">Available information depends on the records entered and updates shared by your team. FabriTrack does not claim automatic production, inventory or accounting integrations.</p>
      </section>

      <section className="project-catalog-section" id="project-catalog">
        <div className="project-catalog-heading">
          <p className="eyebrow">FABRITRACK PROJECT CATALOGUE</p>
          <h2>Everything we have built,<br /><em>in one clear view.</em></h2>
          <p>Explore the key website experiences, business workflows and engineering foundations currently represented in the FabriTrack project.</p>
        </div>
        <div className="project-catalog-track" aria-label="FabriTrack project feature catalogue">
          <article className="project-catalog-card"><span className="catalog-index">01 / CUSTOMER EXPERIENCE</span><div className="catalog-mark">⌕</div><h3>Customer Enquiries</h3><p>Structured project requests with work type, material, quantity, dimensions and location.</p><span className="catalog-status">WEBSITE FEATURE</span></article>
          <article className="project-catalog-card"><span className="catalog-index">02 / ESTIMATION</span><div className="catalog-mark">₹</div><h3>Smart Cost Estimator</h3><p>Indicative estimates using material weight, rates, labour, overhead, margin and GST.</p><span className="catalog-status">WEBSITE FEATURE</span></article>
          <article className="project-catalog-card"><span className="catalog-index">03 / CUSTOMER PORTAL</span><div className="catalog-mark">◎</div><h3>Customer Account</h3><p>Customer sign-in and access to account-linked enquiries and updates made available to the customer.</p><span className="catalog-status">PORTAL WORKFLOW</span></article>
          <article className="project-catalog-card"><span className="catalog-index">04 / QUOTATIONS</span><div className="catalog-mark">▤</div><h3>Quotation Records</h3><p>Quotation preparation, decision workflow and PDF quotation records for business follow-up.</p><span className="catalog-status">BUSINESS WORKFLOW</span></article>
          <article className="project-catalog-card"><span className="catalog-index">05 / PROJECT COORDINATION</span><div className="catalog-mark">⌁</div><h3>Project Updates & Feedback</h3><p>Project information, shared progress updates and customer feedback workflows.</p><span className="catalog-status">PORTAL WORKFLOW</span></article>
          <article className="project-catalog-card"><span className="catalog-index">06 / WORKSHOP NETWORK</span><div className="catalog-mark">⚙</div><h3>Workshop Partnership</h3><p>Workshop introduction form to share business details, specialities and service locations.</p><span className="catalog-status">WEBSITE FEATURE</span></article>
          <article className="project-catalog-card"><span className="catalog-index">07 / ADMINISTRATION</span><div className="catalog-mark">▦</div><h3>Admin & Operations</h3><p>Admin-side tools for managing enquiries, workers, projects and business records.</p><span className="catalog-status">BACKEND WORKFLOW</span></article>
          <article className="project-catalog-card"><span className="catalog-index">08 / SECURITY</span><div className="catalog-mark">◇</div><h3>Account & Data Protection</h3><p>Protected routes, customer-scoped access, validation and security-focused automated tests.</p><span className="catalog-status">SECURITY WORK</span></article>
          <article className="project-catalog-card"><span className="catalog-index">09 / QUALITY ENGINEERING</span><div className="catalog-mark">✓</div><h3>Automated Build & Tests</h3><p>GitHub Actions checks for the Java backend test suite and frontend production build.</p><span className="catalog-status">CI CHECKS</span></article>
        </div>
        <p className="project-catalog-note">This catalogue describes project features and engineering work represented in the codebase. It does not imply that every workflow has completed final end-to-end browser verification or that roadmap integrations are already live.</p>
      </section>

      <section className="quality-section" id="quality">
        <div className="quality-intro">
          <p className="eyebrow">BUILT WITH QUALITY IN MIND</p>
          <h2>More than a website.<br /><em>A connected work platform.</em></h2>
          <p>FabriTrack combines a customer-facing experience with a Java backend, secure account access and practical tools for managing fabrication work.</p>
          <a className="button button-dark" href="https://github.com/Karmaprakash97534/FabriTrack" target="_blank" rel="noreferrer">Explore the project on GitHub <span>↗</span></a>
        </div>
        <div className="quality-content">
          <div className="quality-highlights">
            <article><span className="quality-icon">01</span><div><h3>Modern technology</h3><p>React 18, Vite, Java 17, Spring Boot, Spring Security and PostgreSQL support.</p></div></article>
            <article><span className="quality-icon">02</span><div><h3>Security-conscious design</h3><p>Protected admin routes, customer-scoped records, server-side validation and hashed customer passwords.</p></div></article>
            <article><span className="quality-icon">03</span><div><h3>Practical business workflows</h3><p>Customer enquiries, quotations and PDF records, project updates, feedback and admin analytics.</p></div></article>
            <article><span className="quality-icon">04</span><div><h3>Build and test automation</h3><p>GitHub Actions checks include a frontend production build and backend automated tests.</p></div></article>
          </div>
          <div className="quality-status">
            <div><span className="status-dot status-good"></span><strong>Production build</strong><small>Latest reviewed CI check passed</small></div>
            <div><span className="status-dot status-good"></span><strong>Backend tests</strong><small>Latest reviewed CI check passed</small></div>
            <div><span className="status-dot status-live"></span><strong>Live deployment</strong><small>Public website is hosted on Render</small></div>
            <p>Quality transparency: authenticated admin and customer end-to-end journeys still require final browser verification. No customer count, revenue or certification is claimed.</p>
          </div>
        </div>
      </section>
      <section className="cloud-section" id="cloud-ready">
        <div className="cloud-heading">
          <p className="eyebrow">ENGINEERED TO SCALE</p>
          <h2>Smarter workflows.<br /><em>Cloud-ready foundations.</em></h2>
          <p>Our engineering roadmap combines practical algorithms with managed cloud services to help FabriTrack grow reliably as workshop and customer activity increases.</p>
        </div>
        <div className="cloud-grid">
          <article className="cloud-card">
            <span className="cloud-label">DSA / APPLICATION LOGIC</span><div className="cloud-symbol">⌕</div>
            <h3>Faster discovery and matching</h3>
            <p>Planned algorithmic improvements for finding the right customer, enquiry and workshop records.</p>
            <ul><li>Indexed lookup and efficient filtering</li><li>Priority-based enquiry triage</li><li>Workshop ranking by trade and service area</li><li>Stable sorting for project and payment views</li></ul>
          </article>
          <article className="cloud-card">
            <span className="cloud-label">AWS / CLOUD SERVICES</span><div className="cloud-symbol cloud-symbol-blue">☁</div>
            <h3>Reliable cloud building blocks</h3>
            <p>Proposed AWS integrations for secure files, background work, managed data and operational visibility.</p>
            <ul><li>Amazon S3 — drawings, photos and PDFs</li><li>Amazon SES — email notifications</li><li>Amazon SQS — background task queues</li><li>Amazon CloudWatch — logs and alerts</li></ul>
          </article>
          <article className="cloud-card cloud-card-wide">
            <span className="cloud-label">SAFE IMPLEMENTATION PLAN</span><div className="cloud-symbol cloud-symbol-green">✓</div>
            <h3>Scale in stages, without disrupting the live website</h3>
            <p>Keep the current Render deployment running while each integration is developed, tested and cost-reviewed. PostgreSQL migration, S3 access controls, backups and recovery will be verified before production cutover.</p>
            <div className="cloud-tags"><span>Java 17</span><span>Spring Boot</span><span>React</span><span>DSA</span><span>AWS-ready design</span></div>
            <p className="cloud-disclaimer">Transparency: AWS resources are not provisioned by this showcase. Cloud services and the DSA enhancements listed here are roadmap items until implemented and tested. No AWS deployment or cloud security certification is claimed.</p>
          </article>
        </div>
      </section>
      <section className="workflow" id="how-it-works">
        <div><p className="eyebrow eyebrow-light">A CLEARER WAY TO WORK</p><h2>From first enquiry<br />to final delivery.</h2><p>Keep project requirements and conversations moving through a simple, organised workflow.</p></div>
        <div className="steps"><article><span>01</span><h3>Tell us what you need</h3><p>Submit work type, material, quantity, dimensions and project location.</p></article><article><span>02</span><h3>Review the estimate</h3><p>Discuss the scope and pricing details before moving ahead with the work.</p></article><article><span>03</span><h3>Coordinate the work</h3><p>Follow project status, workforce assignment and delivery progress.</p></article></div>
      </section>
      <section className="section about"><div className="about-art"><span>F<span>/</span>T</span><small>A CONNECTED FABRICATION WORKSPACE</small></div><div className="about-copy"><p className="eyebrow">ABOUT FABRITRACK</p><h2>Less chasing details.<br />More focus on the work.</h2><p>FabriTrack brings the key steps of fabrication agency work into one organised workflow. Customers can send project requirements, while the team can manage enquiries, workers, projects and quotations from a secure dashboard.</p><ul><li>Structured customer enquiries</li><li>Worker and project coordination</li><li>Quotation calculation and PDF records</li></ul><a className="button button-dark" href="/customer.html">Open customer portal <span>→</span></a></div></section>
      <section className="partner-section" id="partners"><div className="section-heading"><div><p className="eyebrow">FOR FABRICATION BUSINESSES</p><h2>Grow your workshop<br />with FabriTrack.</h2></div><p>Introduce your workshop and the work you specialise in. Partnership and commission terms are discussed clearly before any work begins.</p></div>
        <div className="partner-grid"><article><span>01 / NETWORK</span><h3>Get discovered</h3><p>Share your workshop capabilities and service locations so relevant enquiries can be discussed with you.</p></article><article><span>02 / AGREEMENT</span><h3>Clear terms first</h3><p>Any order commission is agreed with the workshop in advance. No automatic or hidden deductions.</p></article><article><span>03 / WORKSPACE</span><h3>Optional tools</h3><p>Enquiry, quotation and project-tracking tools can be offered separately with pricing shared before subscription.</p></article></div>
        <div className="partner-form-panel"><div><p className="eyebrow">JOIN THE NETWORK</p><h3>Are you a fabricator or workshop owner?</h3><p>Send your details. Our team can review your request and contact you.</p></div><EnquiryForm partner /></div>
      </section>
      <section className="enquiry-section" id="enquiry"><div className="enquiry-copy"><p className="eyebrow eyebrow-light">LET'S DISCUSS YOUR REQUIREMENT</p><h2>Have a project<br />in mind?</h2><p>Share a few details. Your enquiry will be sent to the FabriTrack workspace for follow-up.</p><div className="contact-note"><span>↳</span><div><strong>Give us the project basics</strong><small>Work type, material, quantity and location help describe your requirement.</small></div></div></div><div className="enquiry-panel"><div className="form-heading"><h3>Request a callback</h3><span>PROJECT ENQUIRY</span></div><EnquiryForm /></div></section>
      <section className="share-section"><div><p className="eyebrow">HELP MORE PEOPLE DISCOVER US</p><h2>Know someone planning<br />a fabrication project?</h2><p>Share FabriTrack with customers, contractors and workshop owners across Madhya Pradesh.</p></div><div className="share-actions"><a className="button button-gold" href={'https://wa.me/?text=' + encodeURIComponent('Need fabrication work? Send your requirement to FabriTrack: ' + window.location.origin)} target="_blank" rel="noreferrer">Share on WhatsApp ↗</a><a className="button button-outline" href={'https://www.facebook.com/sharer/sharer.php?u=' + encodeURIComponent(window.location.origin)} target="_blank" rel="noreferrer">Facebook ↗</a><a className="button button-outline" href={'https://www.linkedin.com/sharing/share-offsite/?url=' + encodeURIComponent(window.location.origin)} target="_blank" rel="noreferrer">LinkedIn ↗</a><button className="button button-outline" onClick={copyLink}>Copy website link</button><small role="status">{copied ? 'Website link copied.' : 'Instagram profile link can be added when the official account is ready.'}</small><a className="instagram-link" href="https://www.instagram.com/" target="_blank" rel="noreferrer">Open Instagram ↗</a></div></section>
    </main>
    <footer className="footer"><a className="brand" href="/"><span className="brand-mark">F</span>FabriTrack</a><p>Fabrication work, organised from enquiry to delivery.</p><div><a href="/privacy.html">Privacy policy</a><a href="/terms.html">Terms & conditions</a><a href="/customer.html">Customer portal</a></div><small>© {new Date().getFullYear()} FabriTrack. All rights reserved.</small></footer>
  </>;
}

export default App;
