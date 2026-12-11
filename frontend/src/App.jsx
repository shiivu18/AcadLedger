import { useEffect, useState } from 'react';
import {
  GraduationCap,
  LayoutDashboard,
  Users,
  ClipboardCheck,
  Award,
  MessageSquareWarning,
  ShieldCheck,
  History,
  LogOut,
  FileText,
} from 'lucide-react';
import { api, getStoredToken, setStoredToken } from './api/client';
import { StatusBadge } from './components/StatusBadge';
import { TranscriptModal } from './components/TranscriptModal';
import { LoginPage } from './pages/LoginPage';
import { OverviewPage } from './pages/OverviewPage';
import { StudentsPage } from './pages/StudentsPage';
import { ResultsPage } from './pages/ResultsPage';
import { LeaderboardPage } from './pages/LeaderboardPage';
import { ReEvaluationsPage } from './pages/ReEvaluationsPage';
import { AuditLogsPage } from './pages/AuditLogsPage';
import { VerifyPage } from './pages/VerifyPage';

export default function App() {
  const [user, setUser] = useState(null);
  const [booting, setBooting] = useState(true);
  const [departments, setDepartments] = useState([]);
  const [activeTab, setActiveTab] = useState('overview');
  const [verifyCode, setVerifyCode] = useState('');
  const [showOwnTranscript, setShowOwnTranscript] = useState(false);

  const bootstrapSession = async () => {
    const token = getStoredToken();
    if (!token) {
      setBooting(false);
      return;
    }
    try {
      const me = await api.me();
      const depts = await api.listDepartments();
      setUser(me);
      setDepartments(depts);
      setActiveTab(me.role === 'STUDENT' ? 'results' : 'overview');
    } catch {
      setStoredToken(null);
      setUser(null);
    } finally {
      setBooting(false);
    }
  };

  useEffect(() => {
    bootstrapSession();
  }, []);

  const handleLogin = async (email, password) => {
    const res = await api.login(email, password);
    setStoredToken(res.accessToken);
    const depts = await api.listDepartments();
    setDepartments(depts);
    setUser(res.user);
    setActiveTab(res.user.role === 'STUDENT' ? 'results' : 'overview');
  };

  const handleLogout = () => {
    setStoredToken(null);
    setUser(null);
  };

  if (booting) {
    return (
      <div className="min-h-screen bg-slate-50 flex items-center justify-center text-sm text-slate-500">
        Initializing AcadLedger...
      </div>
    );
  }

  if (!user) {
    return <LoginPage onLogin={handleLogin} />;
  }

  const navItems = [
    ...(user.role !== 'STUDENT'
      ? [
          { id: 'overview', label: 'Overview', icon: LayoutDashboard },
          { id: 'students', label: 'Students', icon: Users },
        ]
      : []),
    { id: 'results', label: 'Results', icon: ClipboardCheck },
    { id: 'leaderboard', label: 'Leaderboard', icon: Award },
    { id: 'reeval', label: 'Re-evaluations', icon: MessageSquareWarning },
    { id: 'verify', label: 'Verify', icon: ShieldCheck },
    ...(user.role !== 'STUDENT' ? [{ id: 'audit', label: 'Audit Trail', icon: History }] : []),
  ];

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col">
      <header className="bg-white border-b border-slate-200 sticky top-0 z-30">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 h-14 flex items-center justify-between gap-4">
          <div className="flex items-center gap-6 overflow-x-auto">
            <div className="flex items-center gap-2 shrink-0">
              <div className="w-7 h-7 rounded bg-slate-900 text-white flex items-center justify-center">
                <GraduationCap className="w-4 h-4" />
              </div>
              <span className="font-bold text-slate-900 tracking-tight">AcadLedger</span>
            </div>

            <nav className="flex items-center gap-1" aria-label="Primary navigation">
              {navItems.map((item) => {
                const Icon = item.icon;
                const active = activeTab === item.id;
                return (
                  <button
                    key={item.id}
                    onClick={() => setActiveTab(item.id)}
                    className={`inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-md text-xs font-medium whitespace-nowrap transition ${
                      active
                        ? 'bg-slate-900 text-white'
                        : 'text-slate-600 hover:text-slate-900 hover:bg-slate-100'
                    }`}
                  >
                    <Icon className="w-3.5 h-3.5" />
                    {item.label}
                  </button>
                );
              })}
            </nav>
          </div>

          <div className="flex items-center gap-3 shrink-0">
            {user.studentId && (
              <button
                onClick={() => setShowOwnTranscript(true)}
                className="inline-flex items-center gap-1 px-2.5 py-1 text-xs font-medium border border-slate-300 rounded-md hover:bg-slate-50"
              >
                <FileText className="w-3.5 h-3.5" />
                My Transcript
              </button>
            )}
            <div className="hidden sm:flex items-center gap-2 text-xs">
              <span className="font-medium text-slate-800">{user.fullName}</span>
              <StatusBadge value={user.role} />
            </div>
            <button
              onClick={handleLogout}
              className="p-1.5 text-slate-500 hover:text-slate-900 hover:bg-slate-100 rounded-md"
              title="Sign out"
              aria-label="Sign out"
            >
              <LogOut className="w-4 h-4" />
            </button>
          </div>
        </div>
      </header>

      <main className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 py-6">
        {activeTab === 'overview' && <OverviewPage departments={departments} />}
        {activeTab === 'students' && (
          <StudentsPage
            user={user}
            departments={departments}
            onVerifyCode={(code) => {
              setVerifyCode(code);
              setActiveTab('verify');
            }}
          />
        )}
        {activeTab === 'results' && <ResultsPage user={user} departments={departments} />}
        {activeTab === 'leaderboard' && <LeaderboardPage departments={departments} />}
        {activeTab === 'reeval' && <ReEvaluationsPage user={user} />}
        {activeTab === 'verify' && <VerifyPage initialCode={verifyCode} />}
        {activeTab === 'audit' && <AuditLogsPage />}
      </main>

      {showOwnTranscript && user.studentId && (
        <TranscriptModal
          studentId={user.studentId}
          onClose={() => setShowOwnTranscript(false)}
          onVerifyCode={(code) => {
            setShowOwnTranscript(false);
            setVerifyCode(code);
            setActiveTab('verify');
          }}
        />
      )}
    </div>
  );
}
