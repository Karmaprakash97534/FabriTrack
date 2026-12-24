import React, { useMemo, useState } from 'react';
import './product-demo.css';

const stages = [
  { id: 'enquiry', label: 'Enquiry received', date: 'Demo · Day 1', detail: 'Customer requirement captured and ready for review.' },
  { id: 'quotation', label: 'Quotation prepared', date: 'Demo · Day 2', detail: 'Indicative estimate reviewed with material and labour assumptions.' },
  { id: 'production', label: 'In production', date: 'Demo · Day 4', detail: 'Workshop work has started; progress can be updated by the team.' },
  { id: 'delivery', label: 'Ready for delivery', date: 'Demo · Day 8', detail: 'Final inspection and handover coordination.' }
];

export default function ProductDemo() {
  const [stage, setStage] = useState(2);
  const [quantity, setQuantity] = useState(2);
  const [activeTab, setActiveTab] = useState('overview');
  const [showHelp, setShowHelp] = useState(false);
  const estimate = useMemo(() => {
    const material = 18500 * quantity;
    const labour = 6200 * quantity;
    const overhead = (material + labour) * 0.08;
    const subtotal = material + labour + overhead;
    const tax = subtotal * 0.18;
    return { material, labour, overhead, tax, total: subtotal + tax };
  }, [quantity]);
  const money = value => new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 0 }).format(value);

  return <div className="demo-page">
    <header className="demo-topbar">
      <a className="demo-brand" href="/"><span>F</span> FabriTrack</a>
      <div className="demo-top-actions"><span className="demo-preview-label">INTERACTIVE PRODUCT PREVIEW</span><a href="/" className="demo-back">← Back to website</a></div>
    </header>
    <main className="demo-main">
      <section className="demo-intro">
        <div><p className="demo-eyebrow">PRODUCT TOUR / WORKSPACE PREVIEW</p><h1>One project.<br/><em>Every detail in view.</em></h1><p>Explore a sample fabrication workflow. Change its stage, review an indicative estimate and see how project information can stay organised.</p></div>
        <div className="demo-intro-note"><span className="demo-live-dot"/> DEMO DATA ONLY <small>Changes stay in this browser session. No customer records are created.</small></div>
      </section>
      <section className="demo-toolbar">
        <div><small>WORKSPACE / PROJECTS /</small><strong>FT-DEMO-024 · Warehouse access gate</strong></div>
        <span className="demo-chip">Sample project</span>
      </section>
      <div className="demo-layout">
        <section className="demo-workspace">
          <div className="demo-tabs" role="tablist" aria-label="Project demo sections">
            <button role="tab" aria-selected={activeTab === 'overview'} className={activeTab === 'overview' ? 'active' : ''} onClick={() => setActiveTab('overview')}>Overview</button>
            <button role="tab" aria-selected={activeTab === 'estimate'} className={activeTab === 'estimate' ? 'active' : ''} onClick={() => setActiveTab('estimate')}>Estimate</button>
            <button role="tab" aria-selected={activeTab === 'timeline'} className={activeTab === 'timeline' ? 'active' : ''} onClick={() => setActiveTab('timeline')}>Timeline</button>
          </div>
          {activeTab === 'overview' && <div className="demo-panel">
            <div className="demo-panel-heading"><div><small>PROJECT OVERVIEW</small><h2>Warehouse access gate</h2></div><span className="demo-status">{stages[stage].label}</span></div>
            <div className="demo-metrics"><article><small>QUANTITY</small><strong>{quantity} units</strong></article><article><small>LOCATION</small><strong>Indore, MP</strong></article><article><small>WORK TYPE</small><strong>MS fabrication</strong></article></div>
            <div className="demo-progress-head"><strong>Project progress</strong><b>{Math.round((stage + 1) / stages.length * 100)}%</b></div>
            <div className="demo-progress"><span style={{ width: ((stage + 1) / stages.length * 100) + '%' }}/></div>
            <div className="demo-stage-controls"><span>Move sample project to:</span><div>{stages.map((item, index) => <button key={item.id} className={stage === index ? 'selected' : ''} onClick={() => setStage(index)}>{index + 1}</button>)}</div></div>
            <p className="demo-hint">Select a numbered stage to simulate a project status update.</p>
          </div>}
          {activeTab === 'estimate' && <div className="demo-panel">
            <div className="demo-panel-heading"><div><small>INDICATIVE COST BREAKDOWN</small><h2>Estimate preview</h2></div><span className="demo-chip">Sample rates</span></div>
            <label className="demo-quantity">Number of units <input type="number" min="1" max="20" value={quantity} onChange={e => setQuantity(Math.max(1, Math.min(20, Number(e.target.value) || 1)))}/></label>
            <dl className="demo-costs"><div><dt>Material</dt><dd>{money(estimate.material)}</dd></div><div><dt>Labour</dt><dd>{money(estimate.labour)}</dd></div><div><dt>Overhead (8%)</dt><dd>{money(estimate.overhead)}</dd></div><div><dt>GST (18%)</dt><dd>{money(estimate.tax)}</dd></div><div className="total"><dt>Indicative total</dt><dd>{money(estimate.total)}</dd></div></dl>
            <p className="demo-hint">Illustrative values only—not a quotation or binding price. Actual rates depend on drawings, material grade, site and workshop review.</p>
          </div>}
          {activeTab === 'timeline' && <div className="demo-panel">
            <div className="demo-panel-heading"><div><small>PROJECT ACTIVITY</small><h2>Progress timeline</h2></div></div>
            <ol className="demo-timeline">{stages.map((item, index) => <li key={item.id} className={index <= stage ? 'done' : ''}><span className="demo-timeline-marker">{index < stage ? '✓' : index + 1}</span><div><strong>{item.label}</strong><small>{item.date}</small><p>{item.detail}</p></div></li>)}</ol>
          </div>}
        </section>
        <aside className="demo-side">
          <div className="demo-side-card"><small>CURRENT PROJECT STAGE</small><div className="demo-stage-number">0{stage + 1}<span>/04</span></div><h3>{stages[stage].label}</h3><p>{stages[stage].detail}</p><button className="demo-next" onClick={() => setStage(current => (current + 1) % stages.length)}>Next demo stage <span>→</span></button></div>
          <div className="demo-side-card demo-side-light"><small>WHAT THIS PREVIEW SHOWS</small><ul><li>Structured project information</li><li>Indicative estimate breakdown</li><li>Stage-based progress tracking</li><li>Clear demo-data boundaries</li></ul></div>
          <button className="demo-help" onClick={() => setShowHelp(value => !value)} aria-expanded={showHelp}>How does this demo work? <span>{showHelp ? '−' : '+'}</span></button>
          {showHelp && <p className="demo-help-copy">This is a front-end simulation using sample data. It does not call the FabriTrack backend, send messages, issue real quotations or change live projects.</p>}
        </aside>
      </div>
      <section className="demo-bottom-cta"><div><p className="demo-eyebrow">READY TO EXPLORE THE REAL WORKSPACE?</p><h2>See the FabriTrack platform.</h2><p>Return to the main website to explore fabrication services, the estimator and project enquiry workflow.</p></div><a href="/#enquiry">Start a project enquiry ↗</a></section>
    </main>
    <footer className="demo-footer"><a href="/">FabriTrack</a><span>Interactive preview · Sample data only</span></footer>
  </div>;
}
