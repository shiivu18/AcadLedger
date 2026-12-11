import { useEffect, useState } from 'react';
import { CheckCircle2, XCircle, Plus } from 'lucide-react';
import { api } from '../api/client';
import { StatusBadge } from '../components/StatusBadge';

export function ReEvaluationsPage({ user }) {
  const isAdmin = user.role === 'ADMIN';
  const [requests, setRequests] = useState([]);
  const [publishedResults, setPublishedResults] = useState([]);
  const [loading, setLoading] = useState(true);
  const [banner, setBanner] = useState({ type: '', text: '' });

  // Student submit form
  const [showNew, setShowNew] = useState(false);
  const [resultId, setResultId] = useState('');
  const [proposedMarks, setProposedMarks] = useState('');
  const [reason, setReason] = useState('');

  // Admin review state
  const [reviewingId, setReviewingId] = useState(null);
  const [revisedMarks, setRevisedMarks] = useState('');
  const [comment, setComment] = useState('');

  const load = () => {
    setLoading(true);
    api
      .listReEvaluations({ size: 50 })
      .then((res) => setRequests(res.content))
      .catch((err) => setBanner({ type: 'error', text: err.message }))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    load();
    if (user.role === 'STUDENT' || isAdmin) {
      api
        .listResults({ status: 'PUBLISHED', size: 50 })
        .then((res) => setPublishedResults(res.content))
        .catch(() => {});
    }
  }, [user.role]);

  const handleSubmitRequest = async (e) => {
    e.preventDefault();
    try {
      await api.createReEvaluation({
        resultId: Number(resultId),
        proposedMarks: proposedMarks ? Number(proposedMarks) : null,
        reason,
      });
      setShowNew(false);
      setResultId('');
      setProposedMarks('');
      setReason('');
      setBanner({ type: 'success', text: 'Re-evaluation request submitted.' });
      load();
    } catch (err) {
      setBanner({ type: 'error', text: err.message });
    }
  };

  const handleReview = async (id, approved) => {
    try {
      await api.reviewReEvaluation(id, {
        approved,
        revisedMarks: approved ? Number(revisedMarks) : null,
        reviewerComment: comment || (approved ? 'Approved after recount' : 'Marks verified accurate'),
      });
      setReviewingId(null);
      setRevisedMarks('');
      setComment('');
      setBanner({
        type: 'success',
        text: approved
          ? 'Approved: marks updated and transcript snapshot re-signed with new HMAC-SHA256 hash.'
          : 'Re-evaluation request rejected.',
      });
      load();
    } catch (err) {
      setBanner({ type: 'error', text: err.message });
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-semibold text-slate-900">Re-evaluation & Grade Amendments</h2>
          <p className="text-sm text-slate-500">
            Post-publication corrections require formal review and automatically re-sign transcripts
          </p>
        </div>

        {(user.role === 'STUDENT' || isAdmin) && (
          <button
            onClick={() => setShowNew(!showNew)}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 text-sm font-medium bg-slate-900 text-white rounded-md hover:bg-slate-800"
          >
            <Plus className="w-4 h-4" />
            New Request
          </button>
        )}
      </div>

      {banner.text && (
        <div
          className={`p-3 rounded-md border text-sm ${
            banner.type === 'error'
              ? 'bg-rose-50 border-rose-200 text-rose-800'
              : 'bg-emerald-50 border-emerald-200 text-emerald-800'
          }`}
        >
          {banner.text}
        </div>
      )}

      {showNew && (
        <form
          onSubmit={handleSubmitRequest}
          className="bg-white border border-slate-200 rounded-lg p-5 space-y-3"
        >
          <h3 className="text-sm font-semibold text-slate-900">
            Submit Re-evaluation Request (Published Results Only)
          </h3>
          <div className="grid sm:grid-cols-2 gap-3">
            <select
              required
              value={resultId}
              onChange={(e) => setResultId(e.target.value)}
              className="px-3 py-2 text-sm border border-slate-300 rounded-md"
            >
              <option value="">Select Published Course Result...</option>
              {publishedResults.map((r) => (
                <option key={r.id} value={r.id}>
                  {r.rollNumber} · {r.courseCode} (Sem {r.semester}) — {r.marksObtained}/{r.maxMarks}
                </option>
              ))}
            </select>
            <input
              type="number"
              min={0}
              max={100}
              value={proposedMarks}
              onChange={(e) => setProposedMarks(e.target.value)}
              placeholder="Expected / Proposed Marks (optional)"
              className="px-3 py-2 text-sm border border-slate-300 rounded-md"
            />
          </div>
          <textarea
            required
            minLength={10}
            rows={2}
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            placeholder="Describe the discrepancy (minimum 10 characters)..."
            className="w-full px-3 py-2 text-sm border border-slate-300 rounded-md"
          />
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setShowNew(false)}
              className="px-3 py-1.5 text-sm border border-slate-300 rounded-md"
            >
              Cancel
            </button>
            <button
              type="submit"
              className="px-3.5 py-1.5 text-sm font-medium bg-slate-900 text-white rounded-md"
            >
              Submit Challenge
            </button>
          </div>
        </form>
      )}

      <div className="space-y-3">
        {loading ? (
          <div className="bg-white border border-slate-200 rounded-lg p-10 text-center text-sm text-slate-500">
            Loading re-evaluation requests...
          </div>
        ) : requests.length === 0 ? (
          <div className="bg-white border border-slate-200 rounded-lg p-10 text-center text-sm text-slate-500">
            No re-evaluation requests found.
          </div>
        ) : (
          requests.map((rr) => (
            <div key={rr.id} className="bg-white border border-slate-200 rounded-lg p-5 space-y-3">
              <div className="flex flex-wrap items-start justify-between gap-2">
                <div>
                  <div className="flex items-center gap-2">
                    <span className="font-mono text-xs font-semibold text-slate-600">
                      {rr.rollNumber}
                    </span>
                    <span className="font-semibold text-slate-900">{rr.studentName}</span>
                    <StatusBadge value={rr.status} />
                  </div>
                  <p className="text-sm text-slate-700 mt-1">
                    <span className="font-mono text-xs text-slate-500 mr-1.5">{rr.courseCode}</span>
                    {rr.courseTitle} (Semester {rr.semester})
                  </p>
                </div>

                <div className="text-right font-mono text-xs space-y-0.5">
                  <p className="text-slate-700">
                    Original: <strong>{rr.originalMarks}</strong>
                    {rr.proposedMarks != null && ` · Proposed: ${rr.proposedMarks}`}
                    {rr.approvedMarks != null && (
                      <span className="text-emerald-700 font-bold">
                        {' '}
                        · Approved: {rr.approvedMarks}
                      </span>
                    )}
                  </p>
                  <p className="text-slate-400">
                    Requested {new Date(rr.createdAt).toLocaleDateString()}
                  </p>
                </div>
              </div>

              <p className="text-sm text-slate-600 bg-slate-50 border border-slate-200 rounded px-3 py-2">
                {rr.reason}
              </p>

              {rr.reviewerComment && (
                <p className="text-xs text-slate-600">
                  <strong>Reviewer ({rr.reviewedByEmail}):</strong> {rr.reviewerComment}
                </p>
              )}

              {isAdmin && rr.status === 'PENDING' && (
                <div className="pt-2 border-t border-slate-100">
                  {reviewingId === rr.id ? (
                    <div className="flex flex-wrap items-center gap-2">
                      <input
                        type="number"
                        min={0}
                        max={100}
                        placeholder="Revised marks (for approval)"
                        value={revisedMarks}
                        onChange={(e) => setRevisedMarks(e.target.value)}
                        className="px-2.5 py-1.5 text-xs border border-slate-300 rounded w-48"
                      />
                      <input
                        type="text"
                        placeholder="Reviewer justification comment"
                        value={comment}
                        onChange={(e) => setComment(e.target.value)}
                        className="flex-1 min-w-[200px] px-2.5 py-1.5 text-xs border border-slate-300 rounded"
                      />
                      <button
                        onClick={() => handleReview(rr.id, true)}
                        disabled={!revisedMarks}
                        className="inline-flex items-center gap-1 px-3 py-1.5 text-xs font-medium bg-emerald-700 text-white rounded disabled:opacity-40"
                      >
                        <CheckCircle2 className="w-3.5 h-3.5" />
                        Approve & Re-sign
                      </button>
                      <button
                        onClick={() => handleReview(rr.id, false)}
                        className="inline-flex items-center gap-1 px-3 py-1.5 text-xs font-medium bg-rose-700 text-white rounded"
                      >
                        <XCircle className="w-3.5 h-3.5" />
                        Reject
                      </button>
                      <button
                        onClick={() => setReviewingId(null)}
                        className="px-2 py-1.5 text-xs text-slate-500"
                      >
                        Cancel
                      </button>
                    </div>
                  ) : (
                    <button
                      onClick={() => {
                        setReviewingId(rr.id);
                        setRevisedMarks(String(rr.proposedMarks ?? rr.originalMarks));
                        setComment('');
                      }}
                      className="text-xs font-medium text-slate-900 underline"
                    >
                      Review Request
                    </button>
                  )}
                </div>
              )}
            </div>
          ))
        )}
      </div>
    </div>
  );
}
