import { useCallback, useEffect, useState } from 'react';
import { api, Page } from './api';

export interface AuditEntry {
  actorId: string | null;
  action: string;
  targetType: string;
  targetId: string | null;
  reason: string | null;
  createdAt: string;
}

export const auditPagePath = (page: number) => `/admin/audit?page=${page}&size=20`;

export function AuditTable({
  data,
  onPageChange,
}: {
  data: Page<AuditEntry>;
  onPageChange: (page: number) => void;
}) {
  const displayedPage = data.totalPages === 0 ? 0 : data.page + 1;
  return (
    <>
      {data.items.length === 0 ? (
        <p>No audit entries.</p>
      ) : (
        <div className="table-scroll">
          <table>
            <thead>
              <tr>
                <th scope="col">When</th>
                <th scope="col">Action</th>
                <th scope="col">Actor ID</th>
                <th scope="col">Target</th>
                <th scope="col">Reason</th>
              </tr>
            </thead>
            <tbody>
              {data.items.map((entry, index) => (
                <tr
                  key={`${entry.createdAt}-${entry.action}-${entry.targetId}-${index}`}
                >
                  <td>{new Date(entry.createdAt).toLocaleString('en-ZA')}</td>
                  <td>{entry.action.replaceAll('_', ' ')}</td>
                  <td>{entry.actorId ?? '—'}</td>
                  <td>
                    {entry.targetType}
                    {entry.targetId && <code>{entry.targetId}</code>}
                  </td>
                  <td>{entry.reason ?? '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <div className="actions">
        <button disabled={data.page <= 0} onClick={() => onPageChange(data.page - 1)}>
          Previous
        </button>
        <span>
          Page {displayedPage} of {data.totalPages} · {data.totalElements} entries
        </span>
        <button
          disabled={data.page + 1 >= data.totalPages}
          onClick={() => onPageChange(data.page + 1)}
        >
          Next
        </button>
      </div>
    </>
  );
}

export default function Audit() {
  const [page, setPage] = useState(0);
  const [data, setData] = useState<Page<AuditEntry> | null>(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    setError('');
    setData(null);
    setLoading(true);
    try {
      setData(await api<Page<AuditEntry>>(auditPagePath(page)));
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to load the audit log.');
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <section>
      <h1>Audit log</h1>
      {error && <p className="error">{error}</p>}
      {loading && !data && <p>Loading audit entries…</p>}
      {error && (
        <button onClick={() => void load()} disabled={loading}>
          Try again
        </button>
      )}
      {data && <AuditTable data={data} onPageChange={setPage} />}
    </section>
  );
}
