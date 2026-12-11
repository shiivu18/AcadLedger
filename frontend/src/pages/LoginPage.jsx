import { useState } from 'react';
import { GraduationCap, ShieldCheck, KeyRound, AlertCircle } from 'lucide-react';
import { VerifyPage } from './VerifyPage';

const DEMO_ACCOUNTS = [
  {
    label: 'Exam Controller',
    role: 'ADMIN',
    email: 'controller@acadledger.edu',
    pass: 'Admin@123',
    hint: 'Full access: publish & sign transcripts, approve re-evaluations, manage registry',
  },
  {
    label: 'Course Faculty',
    role: 'FACULTY',
    email: 'faculty@acadledger.edu',
    pass: 'Faculty@123',
    hint: 'Enter/edit draft marks, bulk CSV import, submit semester grades',
  },
  {
    label: 'Student Portal',
    role: 'STUDENT',
    email: 'ananya@acadledger.edu',
    pass: 'Student@123',
    hint: 'View signed transcripts, check leaderboard rank, file re-evaluation requests',
  },
];

export function LoginPage({ onLogin }) {
  const [tab, setTab] = useState('signin');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError('');
    try {
      await onLogin(email, password);
    } catch (err) {
      setError(err.message || 'Invalid credentials');
    } finally {
      setLoading(false);
    }
  };

  const quickFill = (acct) => {
    setEmail(acct.email);
    setPassword(acct.pass);
    setError('');
  };

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col">
      <header className="bg-white border-b border-slate-200 px-6 py-4">
        <div className="max-w-6xl mx-auto flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-2.5">
            <div className="w-8 h-8 rounded-md bg-slate-900 text-white flex items-center justify-center">
              <GraduationCap className="w-5 h-5" />
            </div>
            <div>
              <h1 className="text-base font-bold text-slate-900 leading-tight">AcadLedger</h1>
              <p className="text-xs text-slate-500">
                Academic Result Lifecycle & Transcript Verification
              </p>
            </div>
          </div>

          <div className="inline-flex rounded-md border border-slate-200 bg-slate-100 p-0.5 text-sm">
            <button
              type="button"
              onClick={() => setTab('signin')}
              className={`px-3 py-1.5 rounded text-xs font-medium transition ${
                tab === 'signin'
                  ? 'bg-white text-slate-900 shadow-xs'
                  : 'text-slate-600 hover:text-slate-900'
              }`}
            >
              Portal Sign In
            </button>
            <button
              type="button"
              onClick={() => setTab('verify')}
              className={`px-3 py-1.5 rounded text-xs font-medium inline-flex items-center gap-1.5 transition ${
                tab === 'verify'
                  ? 'bg-white text-slate-900 shadow-xs'
                  : 'text-slate-600 hover:text-slate-900'
              }`}
            >
              <ShieldCheck className="w-3.5 h-3.5" />
              Verify Transcript
            </button>
          </div>
        </div>
      </header>

      <main className="flex-1 px-6 py-10">
        {tab === 'verify' ? (
          <VerifyPage />
        ) : (
          <div className="max-w-4xl mx-auto grid md:grid-cols-5 gap-6 items-start">
            <div className="md:col-span-3 bg-white border border-slate-200 rounded-lg p-6">
              <div className="flex items-center gap-2 mb-1">
                <KeyRound className="w-4 h-4 text-slate-700" />
                <h2 className="text-lg font-semibold text-slate-900">Sign in to AcadLedger</h2>
              </div>
              <p className="text-sm text-slate-500 mb-6">
                Role-based access control for Exam Controllers, Faculty, and Students.
              </p>

              {error && (
                <div className="mb-4 flex items-center gap-2 p-3 rounded-md bg-rose-50 border border-rose-200 text-rose-700 text-sm">
                  <AlertCircle className="w-4 h-4 shrink-0" />
                  <span>{error}</span>
                </div>
              )}

              <form onSubmit={handleSubmit} className="space-y-4">
                <div>
                  <label className="block text-xs font-medium text-slate-700 mb-1">
                    Institutional Email
                  </label>
                  <input
                    type="email"
                    required
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="controller@acadledger.edu"
                    className="w-full px-3 py-2 text-sm border border-slate-300 rounded-md focus:outline-none focus:ring-2 focus:ring-slate-900"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-slate-700 mb-1">
                    Password
                  </label>
                  <input
                    type="password"
                    required
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    placeholder="••••••••"
                    className="w-full px-3 py-2 text-sm border border-slate-300 rounded-md focus:outline-none focus:ring-2 focus:ring-slate-900"
                  />
                </div>
                <button
                  type="submit"
                  disabled={loading}
                  className="w-full py-2.5 text-sm font-medium bg-slate-900 text-white rounded-md hover:bg-slate-800 disabled:opacity-50"
                >
                  {loading ? 'Signing in...' : 'Sign In'}
                </button>
              </form>
            </div>

            <div className="md:col-span-2 bg-white border border-slate-200 rounded-lg p-5 space-y-3">
              <div>
                <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
                  Demo Credentials (Dev Profile)
                </p>
                <p className="text-xs text-slate-500 mt-0.5">
                  Click any persona to populate credentials.
                </p>
              </div>

              <div className="space-y-2.5">
                {DEMO_ACCOUNTS.map((acct) => (
                  <button
                    key={acct.email}
                    type="button"
                    onClick={() => quickFill(acct)}
                    className="w-full text-left p-3 rounded-md border border-slate-200 hover:border-slate-400 hover:bg-slate-50 transition"
                  >
                    <div className="flex items-center justify-between">
                      <span className="text-sm font-semibold text-slate-900">{acct.label}</span>
                      <span className="text-[11px] font-mono px-1.5 py-0.5 rounded bg-slate-100 text-slate-700">
                        {acct.role}
                      </span>
                    </div>
                    <p className="text-xs font-mono text-slate-600 mt-1">{acct.email}</p>
                    <p className="text-xs text-slate-500 mt-1 leading-snug">{acct.hint}</p>
                  </button>
                ))}
              </div>
            </div>
          </div>
        )}
      </main>
    </div>
  );
}
