import { useCallback, useEffect, useState } from 'react';
import { api, Listing, Page, photoUrl } from './api';

interface Category {
  id: string;
  name: string;
}

const actions: Record<string, string> = {
  APPROVE: 'Approve',
  REJECT: 'Reject',
  APPROVE_CHANGES: 'Approve changes',
  REJECT_CHANGES: 'Reject changes',
  SUSPEND: 'Suspend',
  REINSTATE: 'Reinstate',
  VERIFY_IDENTITY: 'Mark identity verified',
  REVOKE_IDENTITY: 'Remove identity verification',
};

export function availableActions(listing: Listing): string[] {
  const list: string[] = [];
  if (listing.status === 'PENDING_REVIEW') list.push('APPROVE', 'REJECT');
  if (listing.hasPendingChanges && listing.status !== 'PENDING_REVIEW') {
    list.push('APPROVE_CHANGES', 'REJECT_CHANGES');
  }
  if (listing.status === 'PUBLISHED') list.push('SUSPEND');
  if (listing.status === 'SUSPENDED') list.push('REINSTATE');
  list.push(listing.identityVerified ? 'REVOKE_IDENTITY' : 'VERIFY_IDENTITY');
  return list;
}

function Photo({ id, pending }: { id: string; pending: boolean }) {
  const [url, setUrl] = useState('');
  useEffect(() => {
    let created = '';
    let cancelled = false;
    photoUrl(id).then((value) => {
      if (cancelled) URL.revokeObjectURL(value);
      else setUrl((created = value));
    });
    return () => {
      cancelled = true;
      if (created) URL.revokeObjectURL(created);
    };
  }, [id]);
  return (
    <figure>
      {url && <img src={url} alt="" />}
      {pending && <figcaption>New</figcaption>}
    </figure>
  );
}

export function ListingCard({
  listing,
  categories,
  onChanged,
}: {
  listing: Listing;
  categories: Category[];
  onChanged: () => void;
}) {
  const [reason, setReason] = useState('');
  const [error, setError] = useState('');
  const names = (ids: string[]) => ids.map((id) => categories.find((c) => c.id === id)?.name ?? id).join(', ');

  async function act(action: string) {
    setError('');
    if (!reason.trim()) {
      setError('Give a reason first. It is recorded in the audit log.');
      return;
    }
    try {
      await api(`/admin/businesses/${listing.id}/actions/${action}`, 'POST', { reason, version: listing.version });
      setReason('');
      onChanged();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed.');
    }
  }

  return (
    <article className="card">
      <h2>{listing.name}</h2>
      {listing.pendingName && <p className="changed">New name: {listing.pendingName}</p>}
      <p>
        <span className="badge">{listing.status.replace('_', ' ')}</span>
        {listing.phoneVerified && <span className="badge">Phone verified</span>}
        {listing.identityVerified && <span className="badge">Identity verified</span>}
        {listing.homeBased && <span className="badge">Home-based</span>}
        {listing.agentAssisted && <span className="badge">Agent assisted</span>}
      </p>
      {listing.statusReason && <p>Last reason: {listing.statusReason}</p>}
      <p>{listing.description}</p>
      <dl>
        <dt>Categories</dt>
        <dd>{names(listing.categoryIds)}</dd>
        {listing.pendingCategoryIds.length > 0 && (
          <>
            <dt className="changed">New categories</dt>
            <dd>{names(listing.pendingCategoryIds)}</dd>
          </>
        )}
        <dt>Contact</dt>
        <dd>
          {listing.phone} {listing.whatsapp && `(WhatsApp ${listing.whatsapp})`}
        </dd>
        <dt>Owner</dt>
        <dd>{listing.ownerPhone}</dd>
        <dt>Location</dt>
        <dd>
          {[listing.location?.suburb, listing.location?.landmark, listing.location?.streetAddress]
            .filter(Boolean)
            .join(' · ')}
        </dd>
      </dl>
      <ul>
        {listing.items.map((item) => (
          <li key={item.id}>
            {item.name} {item.price == null ? '' : `R ${item.price.toFixed(2)}`} {item.description}
          </li>
        ))}
      </ul>
      <div className="photos">
        {listing.photos.map((photo) => (
          <Photo key={photo.id} {...photo} />
        ))}
      </div>
      <label>
        Reason
        <input value={reason} maxLength={500} onChange={(e) => setReason(e.target.value)} />
      </label>
      {error && <p className="error">{error}</p>}
      <div className="actions">
        {availableActions(listing).map((action) => (
          <button key={action} onClick={() => act(action)}>
            {actions[action]}
          </button>
        ))}
      </div>
    </article>
  );
}

const filters = [
  { value: '', label: 'To review' },
  { value: 'PUBLISHED', label: 'Published' },
  { value: 'SUSPENDED', label: 'Suspended' },
  { value: 'REJECTED', label: 'Rejected' },
];

export default function Listings() {
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const [data, setData] = useState<Page<Listing> | null>(null);
  const [categories, setCategories] = useState<Category[]>([]);
  const [error, setError] = useState('');

  const load = useCallback(() => {
    setError('');
    api<Page<Listing>>(`/admin/businesses?page=${page}${status && `&status=${status}`}`)
      .then(setData)
      .catch((e: Error) => setError(e.message));
  }, [status, page]);

  useEffect(load, [load]);
  useEffect(() => {
    api<Category[]>('/categories').then(setCategories, () => {});
  }, []);

  return (
    <section>
      <div className="actions">
        {filters.map((f) => (
          <button
            key={f.value}
            className={f.value === status ? 'selected' : ''}
            onClick={() => {
              setStatus(f.value);
              setPage(0);
              setData(null);
            }}
          >
            {f.label}
          </button>
        ))}
      </div>
      {error && <p className="error">{error}</p>}
      {!data && !error && <p>Loading…</p>}
      {data?.items.length === 0 && <p>Nothing here.</p>}
      {data?.items.map((listing) => (
        <ListingCard key={listing.id} listing={listing} categories={categories} onChanged={load} />
      ))}
      {data && data.totalPages > 1 && (
        <div className="actions">
          <button disabled={page === 0} onClick={() => setPage(page - 1)}>
            Previous
          </button>
          <button disabled={page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}>
            Next
          </button>
        </div>
      )}
    </section>
  );
}
