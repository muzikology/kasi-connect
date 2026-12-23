import { FormEvent, useCallback, useEffect, useState } from 'react';
import { api, Page, Report } from './api';

export function Reports() {
  const [reports, setReports] = useState<Report[] | null>(null);
  const [notes, setNotes] = useState<Record<string, string>>({});
  const [error, setError] = useState('');

  const load = useCallback(() => {
    api<Page<Report>>('/admin/reports?size=50')
      .then((page) => setReports(page.items))
      .catch((e: Error) => setError(e.message));
  }, []);
  useEffect(load, [load]);

  async function resolve(id: string, upheld: boolean) {
    setError('');
    const note = notes[id]?.trim();
    if (!note) return setError('Add a note first.');
    try {
      await api(`/admin/reports/${id}/resolve`, 'POST', { upheld, note });
      load();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed.');
    }
  }

  return (
    <section>
      {error && <p className="error">{error}</p>}
      {reports?.length === 0 && <p>No open reports.</p>}
      {reports?.map((report) => (
        <article className="card" key={report.id}>
          <h2>{report.businessName}</h2>
          <p>
            <span className="badge">{report.reason.replaceAll('_', ' ')}</span>
            {new Date(report.createdAt).toLocaleString('en-ZA')}
          </p>
          <p>{report.details}</p>
          <label>
            Note
            <input
              value={notes[report.id] ?? ''}
              maxLength={500}
              onChange={(e) => setNotes({ ...notes, [report.id]: e.target.value })}
            />
          </label>
          <div className="actions">
            <button onClick={() => resolve(report.id, true)}>Upheld</button>
            <button onClick={() => resolve(report.id, false)}>Dismiss</button>
          </div>
          <p>To act on the listing, find it under Published and suspend it.</p>
        </article>
      ))}
    </section>
  );
}

export function Agents() {
  const [phone, setPhone] = useState('');
  const [reason, setReason] = useState('');
  const [message, setMessage] = useState('');

  async function change(event: FormEvent, granted: boolean) {
    event.preventDefault();
    try {
      await api('/admin/users/agent', 'POST', { phone, granted, reason });
      setMessage(granted ? 'Agent added.' : 'Agent removed.');
    } catch (e) {
      setMessage(e instanceof Error ? e.message : 'Failed.');
    }
  }

  return (
    <form className="card" onSubmit={(e) => change(e, true)}>
      <h2>Signup agents</h2>
      <p>Agents create drafts for business owners, who then verify their own number and submit.</p>
      <label>
        Mobile number
        <input value={phone} onChange={(e) => setPhone(e.target.value)} required />
      </label>
      <label>
        Reason
        <input value={reason} onChange={(e) => setReason(e.target.value)} required />
      </label>
      {message && <p>{message}</p>}
      <div className="actions">
        <button>Add agent</button>
        <button type="button" onClick={(e) => change(e, false)}>
          Remove agent
        </button>
      </div>
    </form>
  );
}
