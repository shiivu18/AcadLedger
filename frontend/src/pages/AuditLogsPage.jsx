import { useEffect, useState } from 'react';
import { api } from '../api/client';

export function AuditLogsPage() {
  const [logs, setLogs] = useState([]);
  const [entityType, setEntityType] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    setLoading(true);
    api
      .listAuditLogs({ entityType: entityType || undefined, size: 40 })
      .then((res) => {
        setLogs(res.content);
        setError('');
      })
      .catch((err) => setError(err.message))
      .finally(() => setLoading(false));
  }, [entityType]);

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-semibold text-slate-900">Immutable Audit Trail</h2>
          <p className="text-sm text-slate-500">
            Every mutation, bulk import, publication, and re-evaluation logged with correlation IDs
          </p>
        </div>

        <select
          value={entityType}
          onChange={(e) => setEntityType(e.target.value)}
          className="px-3 py-1.5 text-sm bg-white border border-slate-300 rounded-md"
        >
          <option value="">All Entity Types</option>
          <option value="STUDENT">STUDENT</option>
          <option value="ACADEMIC_RESULT">ACADEMIC_RESULT</option>
          <option value="SEMESTER">SEMESTER</option>
          <option value="IMPORT_BATCH">IMPORT_BATCH</option>
          <option value="RE_EVALUATION">RE_EVALUATION</option>
        </select>
      </div>

      {error && (
        <div className="p-3 rounded-md bg-rose-50 border border-rose-200 text-rose-700 text-sm">
          {error}
        </div>
      )}

      <div className="bg-white border border-slate-200 rounded-lg overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-xs text-left">
            <thead className="bg-slate-50 uppercase text-slate-500 border-b border-slate-200">
              <tr>
                <th className="px-4 py-3 font-medium">Timestamp</th>
                <th className="px-4 py-3 font-medium">Correlation ID</th>
                <th className="px-4 py-3 font-medium">Actor</th>
                <th className="px-4 py-3 font-medium">Action</th>
                <th className="px-4 py-3 font-medium">Entity</th>
                <th className="px-4 py-3 font-medium">Before → After</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {loading ? (
                <tr>
                  <td colSpan={6} className="px-4 py-10 text-center text-slate-500">
                    Loading audit log...
                  </td>
                </tr>
              ) : logs.length === 0 ? (
                <tr>
                  <td colSpan={6} className="px-4 py-10 text-center text-slate-500">
                    No audit records found.
                  </td>
                </tr>
              ) : (
                logs.map((a) => (
                  <tr key={a.id} className="hover:bg-slate-50/70">
                    <td className="px-4 py-2.5 font-mono text-slate-500 whitespace-nowrap">
                      {new Date(a.createdAt).toLocaleString()}
                    </td>
                    <td className="px-4 py-2.5 font-mono text-slate-500">{a.correlationId}</td>
                    <td className="px-4 py-2.5">
                      <span className="font-medium text-slate-800">{a.actorEmail}</span>{' '}
                      <span className="text-slate-400">({a.actorRole})</span>
                    </td>
                    <td className="px-4 py-2.5 font-mono font-semibold text-slate-900">
                      {a.action}
                    </td>
                    <td className="px-4 py-2.5 font-mono text-slate-700">
                      {a.entityType}#{a.entityId}
                    </td>
                    <td className="px-4 py-2.5 font-mono text-slate-600 max-w-md truncate">
                      {a.beforeState || '∅'} → {a.afterState || '∅'}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
