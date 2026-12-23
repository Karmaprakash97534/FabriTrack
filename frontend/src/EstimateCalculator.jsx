import React, { useMemo, useState } from 'react';

const money = value => '₹' + Number(value || 0).toLocaleString('en-IN', { maximumFractionDigits: 2 });

export default function EstimateCalculator() {
  const [values, setValues] = useState({
    description: 'Custom fabrication work',
    quantity: '1',
    weight: '100',
    rate: '85',
    labour: '2500',
    other: '500',
    margin: '12',
    gst: '18'
  });
  const update = event => setValues(current => ({ ...current, [event.target.name]: event.target.value }));
  const result = useMemo(() => {
    const quantity = Math.max(1, Number(values.quantity) || 1);
    const material = Math.max(0, Number(values.weight) || 0) * Math.max(0, Number(values.rate) || 0) * quantity;
    const labour = Math.max(0, Number(values.labour) || 0) * quantity;
    const other = Math.max(0, Number(values.other) || 0) * quantity;
    const direct = material + labour + other;
    const margin = direct * Math.max(0, Number(values.margin) || 0) / 100;
    const taxable = direct + margin;
    const gst = taxable * Math.max(0, Number(values.gst) || 0) / 100;
    return { quantity, material, labour, other, direct, margin, taxable, gst, total: taxable + gst };
  }, [values]);
  const fields = [
    ['quantity', 'Quantity', 'number', '1'],
    ['weight', 'Material weight per unit (kg)', 'number', '0.01'],
    ['rate', 'Material rate (₹ / kg)', 'number', '0.01'],
    ['labour', 'Labour per unit (₹)', 'number', '0.01'],
    ['other', 'Other costs per unit (₹)', 'number', '0.01'],
    ['margin', 'Margin (%)', 'number', '0.1'],
    ['gst', 'GST (%)', 'number', '0.1']
  ];
  return <div className="estimate-card">
    <div className="estimate-form">
      <label className="estimate-description">Work description
        <input name="description" value={values.description} onChange={update} maxLength="120" />
      </label>
      <div className="estimate-fields">
        {fields.map(([name, label, type, step]) => <label key={name}>{label}
          <input name={name} type={type} min="0" step={step} value={values[name]} onChange={update} />
        </label>)}
      </div>
      <p className="estimate-note">Use supplier-confirmed weight and current material rates. This calculator does not infer structural dimensions or steel weight.</p>
    </div>
    <aside className="estimate-result" aria-live="polite">
      <p className="eyebrow">INDICATIVE ESTIMATE</p>
      <h3>{money(result.total)}</h3>
      <p className="estimate-result-sub">{values.description || 'Fabrication work'} · {result.quantity} unit(s)</p>
      <dl>
        <div><dt>Material</dt><dd>{money(result.material)}</dd></div>
        <div><dt>Labour</dt><dd>{money(result.labour)}</dd></div>
        <div><dt>Other costs</dt><dd>{money(result.other)}</dd></div>
        <div><dt>Direct cost</dt><dd>{money(result.direct)}</dd></div>
        <div><dt>Margin</dt><dd>{money(result.margin)}</dd></div>
        <div><dt>GST</dt><dd>{money(result.gst)}</dd></div>
        <div className="estimate-total"><dt>Estimated total</dt><dd>{money(result.total)}</dd></div>
      </dl>
      <a className="button button-gold estimate-cta" href="#enquiry">Discuss this estimate <span>↗</span></a>
      <small>Preliminary estimate only. Final pricing depends on drawings, material grade, thickness, wastage, site conditions and supplier quotations.</small>
    </aside>
  </div>;
}
