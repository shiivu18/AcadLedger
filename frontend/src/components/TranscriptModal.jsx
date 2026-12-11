import { useEffect, useState } from 'react';
import { ShieldCheck, X, Copy, Check, AlertCircle } from 'lucide-react';
import { api } from '../api/client';
import { StatusBadge } from './StatusBadge';

export function TranscriptModal({ studentId, onClose, onVerifyCode }) {
  const [transcript, setTranscript] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [copiedCode, setCopiedCode] = useState('');

  useEffect(() => {
    let active = true;
    setLoading(true);
    api
      .getTranscript(studentId)
      .then((data) => {
        if (active) {
          setTranscript(data);
          setError('');
        }
      })
      .catch((err) => {
        if (active) setError(err.message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [studentId]);

  const copyText = (value) => {
    navigator.clipboard.writeText(value);
    setCopiedCode(value);
    setTimeout(() => setCopiedCode(''), 1800);
  };

  return (
    <div
      className="fixed inset-0 z-50 bg-slate-900/40 backdrop-blur-[1px] flex items-center justify-center p-4"
      role="dialog"
      aria-modal="true"
      aria-label="Official Academic Transcript"
    >
      <div className="bg-white border border-slate-200 rounded-lg shadow-xl w-full max-w-4xl max-h-[90vh] flex flex-col">
        <div className="flex items-center justify-between px-6 py-4 border-b border-slate-200">
          <div>
            <p className="text-xs font-medium uppercase tracking-wider text-slate-500">
              Official Academic Record
            </p>
            <h2 className="text-lg font-semibold text-slate-900">
              {transcript ? `${transcript.fullName} (${transcript.rollNumber})` : 'Loading Transcript...'}
            </h2>
          </div>
          <button
            onClick={onClose}
            className="p-1.5 rounded-md text-slate-500 hover:text-slate-800 hover:bg-slate-100"
            aria-label="Close transcript modal"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="overflow-y-auto p-6 space-y-6">
          {loading && (
            <div className="py-12 text-center text-sm text-slate-500">
              Loading semester transcript and cryptographic signatures...
            </div>
          )}

          {error && (
            <div className="flex items-center gap-2 p-3 rounded-md bg-rose-50 border border-rose-200 text-rose-700 text-sm">
              <AlertCircle className="w-4 h-4 shrink-0" />
              <span>{error}</span>
            </div>
          )}

          {transcript && (
            <>
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 p-4 rounded-md bg-slate-50 border border-slate-200">
                <div>
                  <p className="text-xs text-slate-500">Department</p>
                  <p className="text-sm font-semibold text-slate-900">
                    {transcript.departmentCode} · Sem {transcript.currentSemester}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-slate-500">Cumulative CGPA</p>
                  <p className="text-lg font-bold font-mono text-slate-900">
                    {Number(transcript.cgpa).toFixed(2)}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-slate-500">Credits Earned</p>
                  <p className="text-lg font-bold font-mono text-slate-900">
                    {Number(transcript.totalEarnedCredits).toFixed(1)}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-slate-500">Active Backlogs</p>
                  <p
                    className={`text-lg font-bold font-mono ${
                      transcript.totalBacklogs > 0 ? 'text-rose-600' : 'text-emerald-700'
                    }`}
                  >
                    {transcript.totalBacklogs}
                  </p>
                </div>
              </div>

              {transcript.semesters.length === 0 ? (
                <div className="py-10 text-center text-sm text-slate-500 border border-dashed border-slate-200 rounded-md">
                  No academic results recorded for this student yet.
                </div>
              ) : (
                transcript.semesters.map((sem) => (
                  <div key={sem.semester} className="border border-slate-200 rounded-md overflow-hidden">
                    <div className="bg-slate-50 px-4 py-3 border-b border-slate-200 flex flex-wrap items-center justify-between gap-3">
                      <div className="flex items-center gap-3">
                        <span className="font-semibold text-slate-900 text-sm">
                          Semester {sem.semester} ({sem.academicYear})
                        </span>
                        <span className="text-xs font-mono text-slate-600 bg-white px-2 py-0.5 rounded border border-slate-200">
                          SGPA: {Number(sem.sgpa).toFixed(2)}
                        </span>
                        <span className="text-xs text-slate-500">
                          Credits: {Number(sem.earnedCredits).toFixed(1)}/{Number(sem.attemptedCredits).toFixed(1)}
                        </span>
                      </div>

                      {sem.verificationCode ? (
                        <div className="flex items-center gap-2">
                          <span className="inline-flex items-center gap-1 text-xs font-mono text-emerald-700 bg-emerald-50 border border-emerald-200 px-2 py-0.5 rounded">
                            <ShieldCheck className="w-3.5 h-3.5" />
                            {sem.verificationCode}
                          </span>
                          <button
                            onClick={() => copyText(sem.verificationCode)}
                            className="p-1 rounded hover:bg-slate-200 text-slate-600"
                            title="Copy verification code"
                          >
                            {copiedCode === sem.verificationCode ? (
                              <Check className="w-3.5 h-3.5 text-emerald-600" />
                            ) : (
                              <Copy className="w-3.5 h-3.5" />
                            )}
                          </button>
                          {onVerifyCode && (
                            <button
                              onClick={() => onVerifyCode(sem.verificationCode)}
                              className="text-xs font-medium text-slate-800 underline hover:text-slate-950"
                            >
                              Verify
                            </button>
                          )}
                        </div>
                      ) : (
                        <span className="text-xs text-amber-700 bg-amber-50 border border-amber-200 px-2 py-0.5 rounded">
                          Unpublished / Unsigned
                        </span>
                      )}
                    </div>

                    <div className="overflow-x-auto">
                      <table className="w-full text-sm text-left">
                        <thead className="bg-white text-xs uppercase text-slate-500 border-b border-slate-200">
                          <tr>
                            <th className="px-4 py-2.5 font-medium">Course</th>
                            <th className="px-4 py-2.5 font-medium">Credits</th>
                            <th className="px-4 py-2.5 font-medium">Marks</th>
                            <th className="px-4 py-2.5 font-medium">Grade</th>
                            <th className="px-4 py-2.5 font-medium">Status</th>
                          </tr>
                        </thead>
                        <tbody className="divide-y divide-slate-100">
                          {sem.courses.map((c) => (
                            <tr key={c.courseCode} className="hover:bg-slate-50/70">
                              <td className="px-4 py-2.5">
                                <span className="font-mono text-xs text-slate-500 mr-2">
                                  {c.courseCode}
                                </span>
                                <span className="font-medium text-slate-900">{c.courseTitle}</span>
                              </td>
                              <td className="px-4 py-2.5 font-mono text-slate-700">
                                {Number(c.credits).toFixed(1)}
                              </td>
                              <td className="px-4 py-2.5 font-mono text-slate-900">
                                {c.marksObtained}/{c.maxMarks}
                              </td>
                              <td className="px-4 py-2.5">
                                <span
                                  className={`font-mono font-semibold ${
                                    c.passed ? 'text-slate-900' : 'text-rose-600'
                                  }`}
                                >
                                  {c.gradeLetter} ({c.gradePoints})
                                </span>
                              </td>
                              <td className="px-4 py-2.5">
                                <StatusBadge value={c.status} />
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>

                    {sem.signatureHash && (
                      <div className="px-4 py-2 bg-slate-50 border-t border-slate-200 text-[11px] font-mono text-slate-500 truncate">
                        HMAC-SHA256: {sem.signatureHash}
                      </div>
                    )}
                  </div>
                ))
              )}
            </>
          )}
        </div>
      </div>
    </div>
  );
}
