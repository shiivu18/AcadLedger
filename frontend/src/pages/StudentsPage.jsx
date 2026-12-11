import { useEffect, useState } from 'react';
import { Plus, Search, FileText, Trash2, X } from 'lucide-react';
import { api } from '../api/client';
import { TranscriptModal } from '../components/TranscriptModal';

export function StudentsPage({ user, departments, onVerifyCode }) {
  const isAdmin = user.role === 'ADMIN';
  const [students, setStudents] = useState([]);
  const [pageInfo, setPageInfo] = useState({ page: 0, totalPages: 1, totalElements: 0 });
  const [dept, setDept] = useState('');
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [selectedStudentId, setSelectedStudentId] = useState(null);
  const [showCreate, setShowCreate] = useState(false);

  const [form, setForm] = useState({
    rollNumber: '',
    fullName: '',
    email: '',
    departmentCode: departments[0]?.code || 'CSE',
    admissionYear: 2024,
    currentSemester: 5,
  });

  const load = (targetPage = 0) => {
    setLoading(true);
    api
      .listStudents({
        departmentCode: dept || undefined,
        query: query || undefined,
        page: targetPage,
        size: 12,
      })
      .then((res) => {
        setStudents(res.content);
        setPageInfo({
          page: res.page,
          totalPages: Math.max(1, res.totalPages),
          totalElements: res.totalElements,
        });
        setError('');
      })
      .catch((err) => setError(err.message))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    load(0);
  }, [dept]);

  const handleSearch = (e) => {
    e.preventDefault();
    load(0);
  };

  const handleCreate = async (e) => {
    e.preventDefault();
    setError('');
    try {
      await api.createStudent({
        ...form,
        admissionYear: Number(form.admissionYear),
        currentSemester: Number(form.currentSemester),
      });
      setShowCreate(false);
      setForm({
        rollNumber: '',
        fullName: '',
        email: '',
        departmentCode: departments[0]?.code || 'CSE',
        admissionYear: 2024,
        currentSemester: 5,
      });
      load(0);
    } catch (err) {
      setError(err.message);
    }
  };

  const handleDelete = async (s) => {
    if (!window.confirm(`Delete student ${s.rollNumber} (${s.fullName})?`)) return;
    try {
      await api.deleteStudent(s.id);
      load(pageInfo.page);
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-xl font-semibold text-slate-900">Students & Transcripts</h2>
          <p className="text-sm text-slate-500">
            {pageInfo.totalElements} registered student(s) · Click Transcript to view signed records
          </p>
        </div>

        {isAdmin && (
          <button
            onClick={() => setShowCreate(true)}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 text-sm font-medium bg-slate-900 text-white rounded-md hover:bg-slate-800"
          >
            <Plus className="w-4 h-4" />
            Add Student
          </button>
        )}
      </div>

      <div className="flex flex-wrap gap-2">
        <form onSubmit={handleSearch} className="flex flex-1 min-w-[240px] gap-2">
          <div className="relative flex-1">
            <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
            <input
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Search by roll number, name, or email..."
              className="w-full pl-9 pr-3 py-1.5 text-sm bg-white border border-slate-300 rounded-md"
            />
          </div>
          <button
            type="submit"
            className="px-3.5 py-1.5 text-sm font-medium bg-white border border-slate-300 rounded-md hover:bg-slate-50"
          >
            Search
          </button>
        </form>

        <select
          value={dept}
          onChange={(e) => setDept(e.target.value)}
          className="px-3 py-1.5 text-sm bg-white border border-slate-300 rounded-md"
          aria-label="Filter students by department"
        >
          <option value="">All Departments</option>
          {departments.map((d) => (
            <option key={d.code} value={d.code}>
              {d.code}
            </option>
          ))}
        </select>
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
                <th className="px-4 py-3 font-medium">Roll Number</th>
                <th className="px-4 py-3 font-medium">Student</th>
                <th className="px-4 py-3 font-medium">Dept / Sem</th>
                <th className="px-4 py-3 font-medium">CGPA</th>
                <th className="px-4 py-3 font-medium">Credits</th>
                <th className="px-4 py-3 font-medium">Backlogs</th>
                <th className="px-4 py-3 font-medium text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {loading ? (
                <tr>
                  <td colSpan={7} className="px-4 py-10 text-center text-slate-500">
                    Loading students...
                  </td>
                </tr>
              ) : students.length === 0 ? (
                <tr>
                  <td colSpan={7} className="px-4 py-10 text-center text-slate-500">
                    No matching students found.
                  </td>
                </tr>
              ) : (
                students.map((s) => (
                  <tr key={s.id} className="hover:bg-slate-50/70">
                    <td className="px-4 py-3 font-mono text-xs font-semibold text-slate-800">
                      {s.rollNumber}
                    </td>
                    <td className="px-4 py-3">
                      <p className="font-medium text-slate-900">{s.fullName}</p>
                      <p className="text-xs text-slate-500">{s.email}</p>
                    </td>
                    <td className="px-4 py-3 text-slate-700">
                      {s.departmentCode} · Sem {s.currentSemester}
                    </td>
                    <td className="px-4 py-3 font-mono font-semibold text-slate-900">
                      {Number(s.cgpa).toFixed(2)}
                    </td>
                    <td className="px-4 py-3 font-mono text-slate-700">
                      {Number(s.earnedCredits).toFixed(1)}
                    </td>
                    <td className="px-4 py-3 font-mono">
                      <span
                        className={
                          s.backlogCount > 0 ? 'text-rose-600 font-semibold' : 'text-emerald-700'
                        }
                      >
                        {s.backlogCount}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-right space-x-2">
                      <button
                        onClick={() => setSelectedStudentId(s.id)}
                        className="inline-flex items-center gap-1 px-2.5 py-1 text-xs font-medium border border-slate-300 rounded hover:bg-slate-100"
                      >
                        <FileText className="w-3.5 h-3.5" />
                        Transcript
                      </button>
                      {isAdmin && (
                        <button
                          onClick={() => handleDelete(s)}
                          className="p-1 text-slate-400 hover:text-rose-600"
                          title="Delete student"
                        >
                          <Trash2 className="w-4 h-4" />
                        </button>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        {pageInfo.totalPages > 1 && (
          <div className="px-4 py-3 bg-slate-50 border-t border-slate-200 flex items-center justify-between text-xs text-slate-600">
            <span>
              Page {pageInfo.page + 1} of {pageInfo.totalPages}
            </span>
            <div className="space-x-2">
              <button
                disabled={pageInfo.page === 0}
                onClick={() => load(pageInfo.page - 1)}
                className="px-2.5 py-1 bg-white border border-slate-300 rounded disabled:opacity-40"
              >
                Previous
              </button>
              <button
                disabled={pageInfo.page + 1 >= pageInfo.totalPages}
                onClick={() => load(pageInfo.page + 1)}
                className="px-2.5 py-1 bg-white border border-slate-300 rounded disabled:opacity-40"
              >
                Next
              </button>
            </div>
          </div>
        )}
      </div>

      {selectedStudentId && (
        <TranscriptModal
          studentId={selectedStudentId}
          onClose={() => setSelectedStudentId(null)}
          onVerifyCode={(code) => {
            setSelectedStudentId(null);
            onVerifyCode(code);
          }}
        />
      )}

      {showCreate && (
        <div className="fixed inset-0 z-50 bg-slate-900/40 flex items-center justify-center p-4">
          <div className="bg-white border border-slate-200 rounded-lg shadow-xl w-full max-w-md p-6">
            <div className="flex items-center justify-between mb-4">
              <h3 className="text-base font-semibold text-slate-900">Register New Student</h3>
              <button onClick={() => setShowCreate(false)} className="text-slate-500">
                <X className="w-5 h-5" />
              </button>
            </div>
            <form onSubmit={handleCreate} className="space-y-3">
              <input
                required
                placeholder="Roll Number (e.g. 4VV24CS010)"
                value={form.rollNumber}
                onChange={(e) => setForm({ ...form, rollNumber: e.target.value })}
                className="w-full px-3 py-2 text-sm border border-slate-300 rounded-md"
              />
              <input
                required
                placeholder="Full Name"
                value={form.fullName}
                onChange={(e) => setForm({ ...form, fullName: e.target.value })}
                className="w-full px-3 py-2 text-sm border border-slate-300 rounded-md"
              />
              <input
                required
                type="email"
                placeholder="Email"
                value={form.email}
                onChange={(e) => setForm({ ...form, email: e.target.value })}
                className="w-full px-3 py-2 text-sm border border-slate-300 rounded-md"
              />
              <div className="grid grid-cols-3 gap-2">
                <select
                  value={form.departmentCode}
                  onChange={(e) => setForm({ ...form, departmentCode: e.target.value })}
                  className="px-2 py-2 text-sm border border-slate-300 rounded-md"
                >
                  {departments.map((d) => (
                    <option key={d.code} value={d.code}>
                      {d.code}
                    </option>
                  ))}
                </select>
                <input
                  type="number"
                  min={2000}
                  max={2100}
                  value={form.admissionYear}
                  onChange={(e) => setForm({ ...form, admissionYear: e.target.value })}
                  className="px-2 py-2 text-sm border border-slate-300 rounded-md"
                  placeholder="Year"
                />
                <input
                  type="number"
                  min={1}
                  max={8}
                  value={form.currentSemester}
                  onChange={(e) => setForm({ ...form, currentSemester: e.target.value })}
                  className="px-2 py-2 text-sm border border-slate-300 rounded-md"
                  placeholder="Sem"
                />
              </div>
              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setShowCreate(false)}
                  className="px-3.5 py-2 text-sm border border-slate-300 rounded-md"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="px-3.5 py-2 text-sm font-medium bg-slate-900 text-white rounded-md"
                >
                  Create Student
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
