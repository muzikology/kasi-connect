import { useCallback, useEffect, useState } from 'react';
import { AdminReview, api, Page } from './api';

export default function Reviews() {
  const [reviews, setReviews] = useState<AdminReview[] | null>(null);
  const [reasons, setReasons] = useState<Record<string, string>>({});
  const [error, setError] = useState('');
  const [busy, setBusy] = useState<string | null>(null);

  const load = useCallback(() => {
    api<Page<AdminReview>>('/admin/reviews?size=50')
      .then((page) => setReviews(page.items))
      .catch((e: Error) => setError(e.message));
  }, []);
  useEffect(load, [load]);

  async function decide(review: AdminReview, action: 'APPROVE' | 'REJECT') {
    const reason = reasons[review.id]?.trim();
    if (!reason) return setError('Add a reason before deciding.');
    setError('');
    setBusy(review.id);
    try {
      await api(`/admin/reviews/${review.id}/actions`, 'POST', { action, reason });
      setReasons((current) =>
        Object.fromEntries(Object.entries(current).filter(([id]) => id !== review.id)),
      );
      load();
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to moderate review.');
    } finally {
      setBusy(null);
    }
  }

  return (
    <section>
      <h1>Review moderation</h1>
      {error && <p className="error">{error}</p>}
      {reviews === null && !error && <p>Loading reviews…</p>}
      {reviews?.length === 0 && <p>No pending reviews.</p>}
      {reviews?.map((review) => (
        <article className="card" key={review.id}>
          <h2>{review.businessName}</h2>
          <p>
            <span className="badge">{review.rating} / 5 stars</span>
            {new Date(review.createdAt).toLocaleString('en-ZA')}
          </p>
          <p>{review.comment || 'No comment provided.'}</p>
          <p className="muted">Order {review.orderId}</p>
          <label>
            Decision reason
            <input
              value={reasons[review.id] ?? ''}
              maxLength={500}
              onChange={(e) => setReasons({ ...reasons, [review.id]: e.target.value })}
              required
            />
          </label>
          <div className="actions">
            <button disabled={busy !== null} onClick={() => decide(review, 'APPROVE')}>
              Approve
            </button>
            <button disabled={busy !== null} onClick={() => decide(review, 'REJECT')}>
              Reject
            </button>
          </div>
        </article>
      ))}
    </section>
  );
}
