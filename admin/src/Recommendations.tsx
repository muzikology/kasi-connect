import { useCallback, useEffect, useState } from 'react';
import { api, Page, recommendationPhotoUrl } from './api';

export interface CommunityRecommendation {
  id: string;
  submitterId: string;
  name: string;
  description: string | null;
  categoryId: string;
  categoryName: string;
  suburb: string;
  contactPhone: string | null;
  contactPermissionGranted: boolean;
  possibleDuplicate: boolean;
  hasPhoto: boolean;
  businessId: string | null;
  status: string;
  createdAt: string;
  updatedAt: string;
}

export function recommendationActions(item: CommunityRecommendation): string[] {
  if (item.businessId || item.status === 'REJECTED' || item.status === 'PUBLISHED') {
    return [];
  }
  const actions: string[] = [];
  if (item.status === 'SUBMITTED') actions.push('review');
  if (
    item.contactPermissionGranted &&
    item.contactPhone &&
    ['UNDER_REVIEW', 'AWAITING_OWNER_CONFIRMATION'].includes(item.status)
  ) {
    actions.push('invite');
  }
  if (['SUBMITTED', 'UNDER_REVIEW', 'AWAITING_OWNER_CONFIRMATION'].includes(item.status)) {
    actions.push('reject');
  }
  return actions;
}

function RecommendationPhoto({ id }: { id: string }) {
  const [url, setUrl] = useState('');
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let created = '';
    let cancelled = false;
    recommendationPhotoUrl(id)
      .then((value) => {
        if (cancelled) URL.revokeObjectURL(value);
        else setUrl((created = value));
      })
      .catch(() => {
        if (!cancelled) setFailed(true);
      });
    return () => {
      cancelled = true;
      if (created) URL.revokeObjectURL(created);
    };
  }, [id]);

  return url ? (
    <figure>
      <img src={url} alt="Recommended business" />
    </figure>
  ) : failed ? (
    <p>Photo unavailable.</p>
  ) : (
    <p>Loading photo…</p>
  );
}

export function RecommendationCard({
  item,
  onChanged,
}: {
  item: CommunityRecommendation;
  onChanged: () => void;
}) {
  const [reason, setReason] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function act(action: string) {
    setError('');
    if (!reason.trim()) {
      setError('Add a reason first. It is recorded in the audit log.');
      return;
    }
    setBusy(true);
    try {
      await api(`/admin/recommendations/${item.id}/${action}`, 'POST', { reason });
      setReason('');
      onChanged();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'The recommendation could not be updated.');
    } finally {
      setBusy(false);
    }
  }

  const actions = recommendationActions(item);
  return (
    <article className="card">
      <h2>{item.name}</h2>
      <p>
        <span className="badge">{item.status.replaceAll('_', ' ')}</span>
        {item.possibleDuplicate && <span className="badge">Possible duplicate</span>}
      </p>
      <dl>
        <dt>Category</dt>
        <dd>{item.categoryName}</dd>
        <dt>Area</dt>
        <dd>{item.suburb}</dd>
        <dt>Submitted by</dt>
        <dd>{item.submitterId}</dd>
        <dt>Owner contact</dt>
        <dd>
          {item.contactPermissionGranted && item.contactPhone
            ? item.contactPhone
            : 'No contact permission'}
        </dd>
        <dt>Submitted</dt>
        <dd>{new Date(item.createdAt).toLocaleString('en-ZA')}</dd>
      </dl>
      {item.description && <p>{item.description}</p>}
      {item.hasPhoto && <RecommendationPhoto id={item.id} />}
      {actions.length > 0 && (
        <>
          <label>
            Reason
            <input value={reason} maxLength={500} onChange={(event) => setReason(event.target.value)} />
          </label>
          {error && <p className="error">{error}</p>}
          <div className="actions">
            {actions.map((action) => (
              <button key={action} disabled={busy} onClick={() => act(action)}>
                {action === 'review'
                  ? 'Mark under review'
                  : action === 'invite'
                    ? 'Invite owner by SMS'
                    : 'Reject'}
              </button>
            ))}
          </div>
        </>
      )}
    </article>
  );
}

export default function Recommendations() {
  const [page, setPage] = useState(0);
  const [data, setData] = useState<Page<CommunityRecommendation> | null>(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const load = useCallback(() => {
    setError('');
    setLoading(true);
    api<Page<CommunityRecommendation>>(`/admin/recommendations?page=${page}&size=20`)
      .then(setData)
      .catch((e: Error) => setError(e.message))
      .finally(() => setLoading(false));
  }, [page]);

  useEffect(load, [load]);

  return (
    <section>
      {error && (
        <>
          <p className="error">{error}</p>
          <button onClick={load}>Retry</button>
        </>
      )}
      {loading && !data && <p>Loading recommendations…</p>}
      {!loading && !error && data?.items.length === 0 && <p>No recommendations.</p>}
      {data?.items.map((item) => (
        <RecommendationCard key={item.id} item={item} onChanged={load} />
      ))}
      {data && data.totalPages > 1 && (
        <div className="actions">
          <button disabled={page === 0 || loading} onClick={() => setPage(page - 1)}>
            Previous
          </button>
          <span>
            Page {page + 1} of {data.totalPages} · {data.totalElements} recommendations
          </span>
          <button disabled={page + 1 >= data.totalPages || loading} onClick={() => setPage(page + 1)}>
            Next
          </button>
        </div>
      )}
    </section>
  );
}
