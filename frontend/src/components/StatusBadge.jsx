const STYLES = {
  PUBLISHED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  APPROVED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  COMPLETED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  SUBMITTED: 'bg-sky-50 text-sky-700 border-sky-200',
  PENDING: 'bg-amber-50 text-amber-700 border-amber-200',
  PARTIAL: 'bg-amber-50 text-amber-700 border-amber-200',
  DRAFT: 'bg-slate-100 text-slate-700 border-slate-200',
  REJECTED: 'bg-rose-50 text-rose-700 border-rose-200',
  FAILED: 'bg-rose-50 text-rose-700 border-rose-200',
  ADMIN: 'bg-slate-900 text-white border-slate-900',
  FACULTY: 'bg-indigo-50 text-indigo-700 border-indigo-200',
  STUDENT: 'bg-teal-50 text-teal-700 border-teal-200',
};

export function StatusBadge({ value }) {
  const cls = STYLES[value] || 'bg-slate-100 text-slate-700 border-slate-200';
  return (
    <span
      className={`inline-flex items-center px-2 py-0.5 text-xs font-medium rounded border ${cls}`}
    >
      {value}
    </span>
  );
}
