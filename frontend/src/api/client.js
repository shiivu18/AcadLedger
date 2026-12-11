const API_BASE = import.meta.env.VITE_API_BASE_URL || '/api/v1';

const TOKEN_STORAGE_KEY = 'acadledger_token';

export function getStoredToken() {
  return localStorage.getItem(TOKEN_STORAGE_KEY);
}

export function setStoredToken(token) {
  if (token) {
    localStorage.setItem(TOKEN_STORAGE_KEY, token);
  } else {
    localStorage.removeItem(TOKEN_STORAGE_KEY);
  }
}

async function request(path, options = {}) {
  const token = getStoredToken();
  const headers = new Headers(options.headers || {});

  if (token && !options.skipAuth) {
    headers.set('Authorization', `Bearer ${token}`);
  }
  if (!(options.body instanceof FormData) && !headers.has('Content-Type') && options.body) {
    headers.set('Content-Type', 'application/json');
  }

  const res = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers,
  });

  if (res.status === 204) {
    return null;
  }

  const text = await res.text();
  let data = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = { message: text };
  }

  if (!res.ok) {
    const err = new Error(data?.message || `Request failed (${res.status})`);
    err.status = res.status;
    err.fieldErrors = data?.fieldErrors || null;
    err.correlationId = data?.correlationId || res.headers.get('X-Request-ID');
    throw err;
  }

  return data;
}

export const api = {
  login: (email, password) =>
    request('/auth/login', {
      method: 'POST',
      skipAuth: true,
      body: JSON.stringify({ email, password }),
    }),
  me: () => request('/auth/me'),

  verifyTranscript: (code) =>
    request(`/verify/${encodeURIComponent(code.trim())}`, { skipAuth: true }),

  listDepartments: () => request('/departments'),
  listCourses: (params = {}) => {
    const qs = new URLSearchParams();
    if (params.departmentCode) qs.set('departmentCode', params.departmentCode);
    if (params.semester) qs.set('semester', params.semester);
    return request(`/courses?${qs.toString()}`);
  },
  createCourse: (payload) =>
    request('/courses', { method: 'POST', body: JSON.stringify(payload) }),

  listStudents: (params = {}) => {
    const qs = new URLSearchParams();
    if (params.departmentCode) qs.set('departmentCode', params.departmentCode);
    if (params.semester) qs.set('semester', params.semester);
    if (params.query) qs.set('query', params.query);
    qs.set('page', params.page ?? 0);
    qs.set('size', params.size ?? 12);
    return request(`/students?${qs.toString()}`);
  },
  getStudent: (id) => request(`/students/${id}`),
  getTranscript: (id) => request(`/students/${id}/transcript`),
  createStudent: (payload) =>
    request('/students', { method: 'POST', body: JSON.stringify(payload) }),
  updateStudent: (id, payload) =>
    request(`/students/${id}`, { method: 'PUT', body: JSON.stringify(payload) }),
  deleteStudent: (id) =>
    request(`/students/${id}`, { method: 'DELETE' }),

  listResults: (params = {}) => {
    const qs = new URLSearchParams();
    if (params.semester) qs.set('semester', params.semester);
    if (params.status) qs.set('status', params.status);
    if (params.courseCode) qs.set('courseCode', params.courseCode);
    if (params.departmentCode) qs.set('departmentCode', params.departmentCode);
    if (params.studentId) qs.set('studentId', params.studentId);
    qs.set('page', params.page ?? 0);
    qs.set('size', params.size ?? 20);
    return request(`/results?${qs.toString()}`);
  },
  upsertResult: (payload) =>
    request('/results', { method: 'POST', body: JSON.stringify(payload) }),
  updateMarks: (id, marksObtained, expectedVersion) =>
    request(`/results/${id}`, {
      method: 'PUT',
      body: JSON.stringify({ marksObtained, expectedVersion }),
    }),
  submitSemester: (semester, departmentCode) =>
    request('/results/submit', {
      method: 'POST',
      body: JSON.stringify({ semester, departmentCode: departmentCode || null }),
    }),
  publishSemester: (semester, departmentCode, academicYear) =>
    request('/results/publish', {
      method: 'POST',
      body: JSON.stringify({ semester, departmentCode: departmentCode || null, academicYear }),
    }),
  importResultsCsv: (file, idempotencyKey) => {
    const form = new FormData();
    form.append('file', file);
    const headers = {};
    if (idempotencyKey) {
      headers['Idempotency-Key'] = idempotencyKey;
    }
    return request('/results/import', {
      method: 'POST',
      body: form,
      headers,
    });
  },

  listReEvaluations: (params = {}) => {
    const qs = new URLSearchParams();
    if (params.status) qs.set('status', params.status);
    qs.set('page', params.page ?? 0);
    qs.set('size', params.size ?? 20);
    return request(`/reevaluations?${qs.toString()}`);
  },
  createReEvaluation: (payload) =>
    request('/reevaluations', { method: 'POST', body: JSON.stringify(payload) }),
  reviewReEvaluation: (id, payload) =>
    request(`/reevaluations/${id}/review`, { method: 'PATCH', body: JSON.stringify(payload) }),

  getOverview: (params = {}) => {
    const qs = new URLSearchParams();
    if (params.departmentCode) qs.set('departmentCode', params.departmentCode);
    if (params.semester) qs.set('semester', params.semester);
    return request(`/analytics/overview?${qs.toString()}`);
  },
  getLeaderboard: (params = {}) => {
    const qs = new URLSearchParams();
    if (params.departmentCode) qs.set('departmentCode', params.departmentCode);
    if (params.semester) qs.set('semester', params.semester);
    return request(`/analytics/leaderboard?${qs.toString()}`);
  },

  listAuditLogs: (params = {}) => {
    const qs = new URLSearchParams();
    if (params.entityType) qs.set('entityType', params.entityType);
    if (params.action) qs.set('action', params.action);
    if (params.actorEmail) qs.set('actorEmail', params.actorEmail);
    qs.set('page', params.page ?? 0);
    qs.set('size', params.size ?? 25);
    return request(`/audit-logs?${qs.toString()}`);
  },
};
