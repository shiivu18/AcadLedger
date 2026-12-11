import { useEffect, useState } from 'react';
import { ShieldCheck, ShieldAlert, Search } from 'lucide-react';
import { api } from '../api/client';

export function VerifyPage({ initialCode = '' }) {
  const [code, setCode] = useState(initialCode);
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (initialCode) {
      setCode(initialCode);
      runVerify(initialCode);
    }
  }, [initialCode]);

  const runVerify = async (targetCode) => {
    const trimmed = (targetCode || '').trim();
    if (!trimmed) return;
    setLoading(true);
    setError('');
    setResult(null);
    try {
      const data = await api.verifyTranscript(trimmed);
      setResult(data);
    } catch (err) {
      setError(err.message || 'Verification failed');
    } finally {
      setLoading(false);
    }
  };

  const handleSubmit = (e) => {
    e.preventDefault();
    runVerify(code);
  };

  return (
    <div className="max-w-3xl mx-auto space-y-6">
      <div className="bg-white border border-slate-200 rounded-lg p-6">
        <div className="flex items-start gap-3 mb-4">
          <div className="p-2 rounded-md bg-slate-900 text-white">
            <ShieldCheck className="w-5 h-5" />
          </div>
          <div>
            <h2 className="text-lg font-semibold text-slate-900">
              Public Transcript Cryptographic Verification
            </h2>
            <p className="text-sm text-slate-600">
              Verify an official semester transcript using its verification code. Authenticity is
              validated via constant-time HMAC-SHA256 signature comparison against canonical frozen records.
            </p>
          </div>
        </div>

        <form onSubmit={handleSubmit} className="flex flex-col sm:flex-row gap-2">
          <div className="relative flex-1">
            <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
            <input
              type="text"
              value={code}
              onChange={(e) => setCode(e.target.value)}
              placeholder="e.g. VER-S4-4VV22CS001-XXXXXXXX"
              className="w-full pl-9 pr-3 py-2 text-sm font-mono border border-slate-300 rounded-md focus:outline-none focus:ring-2 focus:ring-slate-900"
            />
          </div>
          <button
            type="submit"
            disabled={loading || !code.trim()}
            className="px-4 py-2 text-sm font-medium bg-slate-900 text-white rounded-md hover:bg-slate-800 disabled:opacity-50"
          >
            {loading ? 'Verifying...' : 'Verify Signature'}
          </button>
        </form>
      </div>

      {error && (
        <div className="bg-rose-50 border border-rose-200 rounded-lg p-4 flex items-center gap-3 text-rose-800">
          <ShieldAlert className="w-5 h-5 shrink-0" />
          <div>
            <p className="text-sm font-semibold">Verification Failed</p>
            <p className="text-xs">{error}</p>
          </div>
        </div>
      )}

      {result && (
        <div
          className={`bg-white border rounded-lg overflow-hidden ${
            result.authentic ? 'border-emerald-300' : 'border-rose-300'
          }`}
        >
          <div
            className={`px-6 py-4 flex items-center justify-between border-b ${
              result.authentic
                ? 'bg-emerald-50 border-emerald-200 text-emerald-900'
                : 'bg-rose-50 border-rose-200 text-rose-900'
            }`}
          >
            <div className="flex items-center gap-2.5">
              {result.authentic ? (
                <ShieldCheck className="w-5 h-5 text-emerald-700" />
              ) : (
                <ShieldAlert className="w-5 h-5 text-rose-700" />
              )}
              <div>
                <p className="text-sm font-bold">{result.verificationStatus}</p>
                <p className="text-xs opacity-80 font-mono">{result.verificationCode}</p>
              </div>
            </div>
            <span className="text-xs font-mono">
              Issued {new Date(result.issuedAt).toLocaleString()}
            </span>
          </div>

          <div className="p-6 space-y-5">
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 text-sm">
              <div>
                <p className="text-xs text-slate-500">Student</p>
                <p className="font-semibold text-slate-900">{result.studentName}</p>
                <p className="text-xs font-mono text-slate-500">{result.rollNumber}</p>
              </div>
              <div>
                <p className="text-xs text-slate-500">Cohort</p>
                <p className="font-semibold text-slate-900">
                  {result.departmentCode} · Semester {result.semester}
                </p>
                <p className="text-xs text-slate-500">{result.academicYear}</p>
              </div>
              <div>
                <p className="text-xs text-slate-500">SGPA / CGPA</p>
                <p className="font-bold font-mono text-slate-900">
                  {Number(result.sgpa).toFixed(2)} / {Number(result.cgpa).toFixed(2)}
                </p>
              </div>
              <div>
                <p className="text-xs text-slate-500">Total Credits Earned</p>
                <p className="font-bold font-mono text-slate-900">
                  {Number(result.totalCreditsEarned).toFixed(1)}
                </p>
              </div>
            </div>

            <div className="border border-slate-200 rounded-md overflow-hidden">
              <table className="w-full text-sm text-left">
                <thead className="bg-slate-50 text-xs uppercase text-slate-500 border-b border-slate-200">
                  <tr>
                    <th className="px-4 py-2 font-medium">Code</th>
                    <th className="px-4 py-2 font-medium">Course Title</th>
                    <th className="px-4 py-2 font-medium">Credits</th>
                    <th className="px-4 py-2 font-medium">Marks</th>
                    <th className="px-4 py-2 font-medium">Grade</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {result.courses.map((c) => (
                    <tr key={c.courseCode}>
                      <td className="px-4 py-2 font-mono text-xs text-slate-600">{c.courseCode}</td>
                      <td className="px-4 py-2 font-medium text-slate-900">{c.courseTitle}</td>
                      <td className="px-4 py-2 font-mono">{Number(c.credits).toFixed(1)}</td>
                      <td className="px-4 py-2 font-mono">
                        {c.marksObtained}/{c.maxMarks}
                      </td>
                      <td className="px-4 py-2 font-mono font-semibold">
                        {c.gradeLetter} ({c.gradePoints})
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="p-3 bg-slate-50 border border-slate-200 rounded text-xs font-mono text-slate-600 break-all">
              SHA-256 HMAC Signature: {result.signatureHash}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
