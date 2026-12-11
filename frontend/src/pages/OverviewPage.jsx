import { useEffect, useState } from 'react';
import { Users, BookOpen, CheckCircle2, AlertTriangle, RefreshCw } from 'lucide-react';
import { api } from '../api/client';

export function OverviewPage({ departments }) {
  const [dept, setDept] = useState('');
  const [semester, setSemester] = useState('');
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = () => {
    setLoading(true);
    api
      .getOverview({
        departmentCode: dept || undefined,
        semester: semester ? Number(semester) : undefined,
      })
      .then((res) => {
        setData(res);
        setError('');
      })
      .catch((err) => setError(err.message))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    load();
  }, [dept, semester]);

  const maxGradeCount = data
    ? Math.max(1, ...Object.values(data.gradeDistribution || {}))
    : 1;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-semibold text-slate-900">Academic Overview</h2>
          <p className="text-sm text-slate-500">
            Pass-rate analytics, grade distribution, and at-risk student monitoring
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <select
            value={dept}
            onChange={(e) => setDept(e.target.value)}
            className="px-3 py-1.5 text-sm bg-white border border-slate-300 rounded-md"
            aria-label="Filter by department"
          >
            <option value="">All Departments</option>
            {departments.map((d) => (
              <option key={d.code} value={d.code}>
                {d.code} — {d.name}
              </option>
            ))}
          </select>

          <select
            value={semester}
            onChange={(e) => setSemester(e.target.value)}
            className="px-3 py-1.5 text-sm bg-white border border-slate-300 rounded-md"
            aria-label="Filter by semester"
          >
            <option value="">All Semesters</option>
            {[1, 2, 3, 4, 5, 6, 7, 8].map((s) => (
              <option key={s} value={s}>
                Semester {s}
              </option>
            ))}
          </select>

          <button
            onClick={load}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 text-sm bg-white border border-slate-300 rounded-md hover:bg-slate-50"
          >
            <RefreshCw className="w-3.5 h-3.5" />
            Refresh
          </button>
        </div>
      </div>

      {error && (
        <div className="p-3 rounded-md bg-rose-50 border border-rose-200 text-rose-700 text-sm">
          {error}
        </div>
      )}

      {loading && !data ? (
        <div className="py-12 text-center text-sm text-slate-500">Loading institutional metrics...</div>
      ) : (
        data && (
          <>
            <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
              <KpiCard
                icon={Users}
                label="Active Students"
                value={data.totalStudents}
                sub={`${data.totalCourses} catalog courses`}
              />
              <KpiCard
                icon={CheckCircle2}
                label="Overall Pass Rate"
                value={`${Number(data.overallPassRate).toFixed(1)}%`}
                sub={`Avg CGPA ${Number(data.averageCgpa).toFixed(2)}`}
              />
              <KpiCard
                icon={BookOpen}
                label="Published Results"
                value={data.publishedResults}
                sub={`${data.pendingSubmissions} awaiting publication`}
              />
              <KpiCard
                icon={AlertTriangle}
                label="Pending Re-evaluations"
                value={data.pendingReEvaluations}
                sub={`${data.atRiskStudents.length} at-risk students`}
              />
            </div>

            <div className="grid lg:grid-cols-2 gap-6">
              <div className="bg-white border border-slate-200 rounded-lg p-5">
                <h3 className="text-sm font-semibold text-slate-900 mb-4">
                  Grade Distribution (10-Point Scale)
                </h3>
                <div className="space-y-2.5">
                  {Object.entries(data.gradeDistribution).map(([grade, count]) => {
                    const widthPct = Math.round((count / maxGradeCount) * 100);
                    return (
                      <div key={grade} className="flex items-center gap-3 text-xs">
                        <span className="w-8 font-mono font-semibold text-slate-700">{grade}</span>
                        <div className="flex-1 h-5 bg-slate-100 rounded overflow-hidden">
                          <div
                            className={`h-full rounded transition-all ${
                              grade === 'F' ? 'bg-rose-500' : 'bg-slate-800'
                            }`}
                            style={{ width: `${widthPct}%` }}
                          />
                        </div>
                        <span className="w-8 text-right font-mono text-slate-600">{count}</span>
                      </div>
                    );
                  })}
                </div>
              </div>

              <div className="bg-white border border-slate-200 rounded-lg p-5">
                <h3 className="text-sm font-semibold text-slate-900 mb-4">
                  At-Risk Students (Backlogs or GPA &lt; 6.0)
                </h3>
                {data.atRiskStudents.length === 0 ? (
                  <div className="py-8 text-center text-sm text-slate-500">
                    No at-risk students in this filter scope.
                  </div>
                ) : (
                  <div className="divide-y divide-slate-100">
                    {data.atRiskStudents.map((s) => (
                      <div key={s.studentId} className="py-2.5 flex items-center justify-between text-sm">
                        <div>
                          <p className="font-medium text-slate-900">{s.fullName}</p>
                          <p className="text-xs font-mono text-slate-500">
                            {s.rollNumber} · {s.departmentCode}
                          </p>
                        </div>
                        <div className="text-right">
                          <p className="font-mono font-semibold text-slate-900">
                            GPA {Number(s.gpa).toFixed(2)}
                          </p>
                          <p className="text-xs text-rose-600 font-medium">
                            {s.backlogCount} backlog(s)
                          </p>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </div>

            <div className="bg-white border border-slate-200 rounded-lg overflow-hidden">
              <div className="px-5 py-3.5 border-b border-slate-200">
                <h3 className="text-sm font-semibold text-slate-900">Course-Wise Pass Rates</h3>
              </div>
              <div className="overflow-x-auto">
                <table className="w-full text-sm text-left">
                  <thead className="bg-slate-50 text-xs uppercase text-slate-500 border-b border-slate-200">
                    <tr>
                      <th className="px-5 py-2.5 font-medium">Course</th>
                      <th className="px-5 py-2.5 font-medium">Appeared</th>
                      <th className="px-5 py-2.5 font-medium">Passed</th>
                      <th className="px-5 py-2.5 font-medium">Pass Rate</th>
                      <th className="px-5 py-2.5 font-medium">Avg Marks</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {data.courseBreakdown.map((c) => (
                      <tr key={c.courseCode} className="hover:bg-slate-50">
                        <td className="px-5 py-2.5">
                          <span className="font-mono text-xs text-slate-500 mr-2">{c.courseCode}</span>
                          <span className="font-medium text-slate-900">{c.courseTitle}</span>
                        </td>
                        <td className="px-5 py-2.5 font-mono">{c.totalAppeared}</td>
                        <td className="px-5 py-2.5 font-mono">{c.passedCount}</td>
                        <td className="px-5 py-2.5 font-mono font-medium">
                          {Number(c.passRatePercent).toFixed(1)}%
                        </td>
                        <td className="px-5 py-2.5 font-mono">{Number(c.averageMarks).toFixed(1)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          </>
        )
      )}
    </div>
  );
}

function KpiCard({ icon: Icon, label, value, sub }) {
  return (
    <div className="bg-white border border-slate-200 rounded-lg p-4">
      <div className="flex items-center justify-between text-slate-500 mb-2">
        <span className="text-xs font-medium">{label}</span>
        <Icon className="w-4 h-4" />
      </div>
      <p className="text-2xl font-bold font-mono text-slate-900">{value}</p>
      <p className="text-xs text-slate-500 mt-1">{sub}</p>
    </div>
  );
}
