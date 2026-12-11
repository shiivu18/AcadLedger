import { useEffect, useState } from 'react';
import { Award } from 'lucide-react';
import { api } from '../api/client';

export function LeaderboardPage({ departments }) {
  const [dept, setDept] = useState('');
  const [semester, setSemester] = useState('');
  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    setLoading(true);
    api
      .getLeaderboard({
        departmentCode: dept || undefined,
        semester: semester ? Number(semester) : undefined,
      })
      .then((res) => {
        setRows(res);
        setError('');
      })
      .catch((err) => setError(err.message))
      .finally(() => setLoading(false));
  }, [dept, semester]);

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-semibold text-slate-900">Academic Leaderboard</h2>
          <p className="text-sm text-slate-500">
            Deterministic competition ranking (GPA → Zero Backlogs → Earned Credits → Total Marks)
          </p>
        </div>

        <div className="flex gap-2">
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
          <select
            value={semester}
            onChange={(e) => setSemester(e.target.value)}
            className="px-3 py-1.5 text-sm bg-white border border-slate-300 rounded-md"
          >
            <option value="">Cumulative (All Semesters)</option>
            {[4, 5].map((s) => (
              <option key={s} value={s}>
                Semester {s}
              </option>
            ))}
          </select>
        </div>
      </div>

      {error && (
        <div className="p-3 rounded-md bg-rose-50 border border-rose-200 text-rose-700 text-sm">
          {error}
        </div>
      )}

      <div className="bg-white border border-slate-200 rounded-lg overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-sm text-left">
            <thead className="bg-slate-50 text-xs uppercase text-slate-500 border-b border-slate-200">
              <tr>
                <th className="px-4 py-3 font-medium">Rank</th>
                <th className="px-4 py-3 font-medium">Student</th>
                <th className="px-4 py-3 font-medium">Dept</th>
                <th className="px-4 py-3 font-medium">GPA</th>
                <th className="px-4 py-3 font-medium">Percentile</th>
                <th className="px-4 py-3 font-medium">Total Marks</th>
                <th className="px-4 py-3 font-medium">Backlogs</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {loading ? (
                <tr>
                  <td colSpan={7} className="px-4 py-10 text-center text-slate-500">
                    Computing competition rankings...
                  </td>
                </tr>
              ) : rows.length === 0 ? (
                <tr>
                  <td colSpan={7} className="px-4 py-10 text-center text-slate-500">
                    No ranked students found.
                  </td>
                </tr>
              ) : (
                rows.map((r) => (
                  <tr key={r.studentId} className="hover:bg-slate-50/70">
                    <td className="px-4 py-3 font-mono font-bold text-slate-900">
                      <span className="inline-flex items-center gap-1.5">
                        {r.rank <= 3 && <Award className="w-4 h-4 text-amber-500" />}
                        #{r.rank}
                        {r.tied && (
                          <span className="text-[10px] font-sans font-normal px-1.5 py-0.5 bg-slate-100 rounded text-slate-600">
                            TIED
                          </span>
                        )}
                      </span>
                    </td>
                    <td className="px-4 py-3">
                      <p className="font-medium text-slate-900">{r.fullName}</p>
                      <p className="text-xs font-mono text-slate-500">{r.rollNumber}</p>
                    </td>
                    <td className="px-4 py-3 text-slate-700">{r.departmentCode}</td>
                    <td className="px-4 py-3 font-mono font-bold text-slate-900">
                      {Number(r.gpa).toFixed(2)}
                    </td>
                    <td className="px-4 py-3 font-mono text-slate-700">
                      {Number(r.percentile).toFixed(1)}%
                    </td>
                    <td className="px-4 py-3 font-mono text-slate-700">
                      {r.totalMarks}/{r.maxTotalMarks}
                    </td>
                    <td className="px-4 py-3 font-mono">
                      <span className={r.backlogCount > 0 ? 'text-rose-600 font-semibold' : 'text-emerald-700'}>
                        {r.backlogCount}
                      </span>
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
