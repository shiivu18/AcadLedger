import { useEffect, useState } from 'react';
import { Upload, Send, ShieldCheck, Edit3, Check, X, Download } from 'lucide-react';
import { api } from '../api/client';
import { StatusBadge } from '../components/StatusBadge';

export function ResultsPage({ user, departments }) {
  const isAdmin = user.role === 'ADMIN';
  const canEdit = user.role === 'ADMIN' || user.role === 'FACULTY';

  const [results, setResults] = useState([]);
  const [semester, setSemester] = useState('5');
  const [status, setStatus] = useState('');
  const [dept, setDept] = useState('');
  const [loading, setLoading] = useState(true);
  const [banner, setBanner] = useState({ type: '', text: '' });

  const [editingId, setEditingId] = useState(null);
  const [editMarks, setEditMarks] = useState('');
  const [editVersion, setEditVersion] = useState(0);

  // Bulk CSV Import state
  const [csvFile, setCsvFile] = useState(null);
  const [idemKey, setIdemKey] = useState(() => `batch-${Date.now()}`);
  const [importResult, setImportResult] = useState(null);
  const [importing, setImporting] = useState(false);

  const load = () => {
    setLoading(true);
    api
      .listResults({
        semester: semester ? Number(semester) : undefined,
        status: status || undefined,
        departmentCode: dept || undefined,
        size: 50,
      })
      .then((res) => setResults(res.content))
      .catch((err) => setBanner({ type: 'error', text: err.message }))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    load();
  }, [semester, status, dept]);

  const startEdit = (r) => {
    setEditingId(r.id);
    setEditMarks(String(r.marksObtained));
    setEditVersion(r.version);
  };

  const saveEdit = async (id) => {
    try {
      await api.updateMarks(id, Number(editMarks), editVersion);
      setEditingId(null);
      setBanner({ type: 'success', text: 'Marks updated with optimistic version lock.' });
      load();
    } catch (err) {
      setBanner({ type: 'error', text: err.message });
    }
  };

  const handleSubmitSem = async () => {
    const targetSem = Number(semester || 5);
    try {
      const res = await api.submitSemester(targetSem, dept);
      setBanner({ type: 'success', text: res.message });
      load();
    } catch (err) {
      setBanner({ type: 'error', text: err.message });
    }
  };

  const handlePublishSem = async () => {
    const targetSem = Number(semester || 5);
    try {
      const res = await api.publishSemester(targetSem, dept, '2026-27');
      setBanner({ type: 'success', text: res.message });
      load();
    } catch (err) {
      setBanner({ type: 'error', text: err.message });
    }
  };

  const handleCsvUpload = async (e) => {
    e.preventDefault();
    if (!csvFile) return;
    setImporting(true);
    setBanner({ type: '', text: '' });
    try {
      const res = await api.importResultsCsv(csvFile, idemKey);
      setImportResult(res);
      load();
    } catch (err) {
      setBanner({ type: 'error', text: err.message });
    } finally {
      setImporting(false);
    }
  };

  const downloadTemplate = () => {
    const sample = [
      'rollNumber,courseCode,semester,academicYear,marksObtained',
      '4VV22CS002,CS502,5,2026-27,88',
      '4VV22CS003,CS502,5,2026-27,94',
      '4VV22CS004,CS501,5,2026-27,63',
    ].join('\n');
    const blob = new Blob([sample], { type: 'text/csv' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'acadledger_marks_template.csv';
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-semibold text-slate-900">Results & Publication Lifecycle</h2>
          <p className="text-sm text-slate-500">
            DRAFT → SUBMITTED → PUBLISHED (frozen & cryptographically signed)
          </p>
        </div>

        {canEdit && (
          <div className="flex flex-wrap items-center gap-2">
            <button
              onClick={handleSubmitSem}
              className="inline-flex items-center gap-1.5 px-3 py-2 text-xs font-medium bg-white border border-slate-300 rounded-md hover:bg-slate-50"
            >
              <Send className="w-3.5 h-3.5" />
              Submit Sem {semester || 5} Drafts
            </button>
            {isAdmin && (
              <button
                onClick={handlePublishSem}
                className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-medium bg-slate-900 text-white rounded-md hover:bg-slate-800"
              >
                <ShieldCheck className="w-3.5 h-3.5" />
                Publish & Sign Sem {semester || 5}
              </button>
            )}
          </div>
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

      {canEdit && (
        <div className="bg-white border border-slate-200 rounded-lg p-5 space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h3 className="text-sm font-semibold text-slate-900">
                Idempotent Bulk CSV Marks Import
              </h3>
              <p className="text-xs text-slate-500">
                Validates rows independently without aborting valid entries. Uses{' '}
                <code className="bg-slate-100 px-1 rounded">Idempotency-Key</code> to prevent
                duplicate batch ingestion.
              </p>
            </div>
            <button
              type="button"
              onClick={downloadTemplate}
              className="inline-flex items-center gap-1.5 px-2.5 py-1.5 text-xs font-medium border border-slate-300 rounded hover:bg-slate-50"
            >
              <Download className="w-3.5 h-3.5" />
              Sample CSV
            </button>
          </div>

          <form onSubmit={handleCsvUpload} className="flex flex-wrap items-center gap-3">
            <input
              type="file"
              accept=".csv,text/csv"
              onChange={(e) => setCsvFile(e.target.files?.[0] || null)}
              className="text-xs file:mr-3 file:py-1.5 file:px-3 file:rounded file:border file:border-slate-300 file:bg-slate-50 file:text-slate-700"
            />
            <div className="flex items-center gap-1.5">
              <span className="text-xs text-slate-500">Idempotency-Key:</span>
              <input
                type="text"
                value={idemKey}
                onChange={(e) => setIdemKey(e.target.value)}
                className="px-2 py-1 text-xs font-mono border border-slate-300 rounded w-44"
              />
              <button
                type="button"
                onClick={() => setIdemKey(`batch-${Date.now()}`)}
                className="text-xs text-slate-600 underline"
              >
                New Key
              </button>
            </div>
            <button
              type="submit"
              disabled={!csvFile || importing}
              className="inline-flex items-center gap-1.5 px-3.5 py-1.5 text-xs font-medium bg-slate-900 text-white rounded-md hover:bg-slate-800 disabled:opacity-50"
            >
              <Upload className="w-3.5 h-3.5" />
              {importing ? 'Importing...' : 'Upload & Process'}
            </button>
          </form>

          {importResult && (
            <div className="p-3 rounded-md bg-slate-50 border border-slate-200 text-xs space-y-2">
              <div className="flex flex-wrap items-center gap-3">
                <StatusBadge value={importResult.status} />
                <span className="font-mono">
                  Total: {importResult.totalRows} · Saved: {importResult.successRows} · Failed:{' '}
                  {importResult.failedRows}
                </span>
                {importResult.deduplicated && (
                  <span className="px-2 py-0.5 rounded bg-sky-100 text-sky-800 font-medium">
                    Idempotent Replay (No Duplicate Writes)
                  </span>
                )}
              </div>
              {importResult.errors?.length > 0 && (
                <ul className="space-y-1 text-rose-700 font-mono">
                  {importResult.errors.map((err, idx) => (
                    <li key={idx}>
                      Row {err.rowNumber} ({err.rollNumber || '?'} / {err.courseCode || '?'}):{' '}
                      {err.reason}
                    </li>
                  ))}
                </ul>
              )}
            </div>
          )}
        </div>
      )}

      <div className="flex flex-wrap gap-2">
        <select
          value={semester}
          onChange={(e) => setSemester(e.target.value)}
          className="px-3 py-1.5 text-sm bg-white border border-slate-300 rounded-md"
        >
          <option value="">All Semesters</option>
          {[1, 2, 3, 4, 5, 6, 7, 8].map((s) => (
            <option key={s} value={s}>
              Semester {s}
            </option>
          ))}
        </select>
        <select
          value={status}
          onChange={(e) => setStatus(e.target.value)}
          className="px-3 py-1.5 text-sm bg-white border border-slate-300 rounded-md"
        >
          <option value="">All Statuses</option>
          <option value="DRAFT">DRAFT</option>
          <option value="SUBMITTED">SUBMITTED</option>
          <option value="PUBLISHED">PUBLISHED</option>
        </select>
        <select
          value={dept}
          onChange={(e) => setDept(e.target.value)}
          className="px-3 py-1.5 text-sm bg-white border border-slate-300 rounded-md"
        >
          <option value="">All Departments</option>
          {departments.map((d) => (
            <option key={d.code} value={d.code}>
              {d.code}
            </option>
          ))}
        </select>
      </div>

      <div className="bg-white border border-slate-200 rounded-lg overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="bg-slate-50 text-xs uppercase text-slate-500 border-b border-slate-200">
              <tr>
                <th className="px-4 py-3 font-medium">Student</th>
                <th className="px-4 py-3 font-medium">Course</th>
                <th className="px-4 py-3 font-medium">Sem</th>
                <th className="px-4 py-3 font-medium">Marks</th>
                <th className="px-4 py-3 font-medium">Grade</th>
                <th className="px-4 py-3 font-medium">Status</th>
                <th className="px-4 py-3 font-medium">Ver</th>
                {canEdit && <th className="px-4 py-3 font-medium text-right">Edit</th>}
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {loading ? (
                <tr>
                  <td colSpan={8} className="px-4 py-10 text-center text-slate-500">
                    Loading results...
                  </td>
                </tr>
              ) : results.length === 0 ? (
                <tr>
                  <td colSpan={8} className="px-4 py-10 text-center text-slate-500">
                    No results found for selected filters.
                  </td>
                </tr>
              ) : (
                results.map((r) => (
                  <tr key={r.id} className="hover:bg-slate-50/70">
                    <td className="px-4 py-2.5">
                      <p className="font-medium text-slate-900">{r.studentName}</p>
                      <p className="text-xs font-mono text-slate-500">{r.rollNumber}</p>
                    </td>
                    <td className="px-4 py-2.5">
                      <span className="font-mono text-xs text-slate-500 mr-1.5">{r.courseCode}</span>
                      <span className="text-slate-800">{r.courseTitle}</span>
                    </td>
                    <td className="px-4 py-2.5 font-mono">S{r.semester}</td>
                    <td className="px-4 py-2.5 font-mono">
                      {editingId === r.id ? (
                        <input
                          type="number"
                          min={0}
                          max={r.maxMarks}
                          value={editMarks}
                          onChange={(e) => setEditMarks(e.target.value)}
                          className="w-20 px-2 py-1 text-xs border border-slate-400 rounded"
                        />
                      ) : (
                        `${r.marksObtained}/${r.maxMarks}`
                      )}
                    </td>
                    <td className="px-4 py-2.5 font-mono font-semibold">
                      <span className={r.passed ? 'text-slate-900' : 'text-rose-600'}>
                        {r.gradeLetter}
                      </span>
                    </td>
                    <td className="px-4 py-2.5">
                      <StatusBadge value={r.status} />
                    </td>
                    <td className="px-4 py-2.5 font-mono text-xs text-slate-400">v{r.version}</td>
                    {canEdit && (
                      <td className="px-4 py-2.5 text-right">
                        {r.status === 'PUBLISHED' ? (
                          <span className="text-xs text-slate-400">Locked</span>
                        ) : editingId === r.id ? (
                          <span className="inline-flex gap-1">
                            <button
                              onClick={() => saveEdit(r.id)}
                              className="p-1 text-emerald-700 hover:bg-emerald-50 rounded"
                              title="Save marks"
                            >
                              <Check className="w-4 h-4" />
                            </button>
                            <button
                              onClick={() => setEditingId(null)}
                              className="p-1 text-slate-500 hover:bg-slate-100 rounded"
                              title="Cancel"
                            >
                              <X className="w-4 h-4" />
                            </button>
                          </span>
                        ) : (
                          <button
                            onClick={() => startEdit(r)}
                            className="p-1 text-slate-500 hover:text-slate-900 rounded"
                            title="Edit draft marks"
                          >
                            <Edit3 className="w-4 h-4" />
                          </button>
                        )}
                      </td>
                    )}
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
