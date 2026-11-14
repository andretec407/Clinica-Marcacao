import { demoLogin, demoRequest } from './demoApi'

// URL-base centralizada: vem do .env (VITE_API_URL) ou usa o padrão local.
const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:3000/api'

const TOKEN_KEY = 'nassau_token'
const USER_KEY = 'nassau_user'
const DEMO_KEY = 'nassau_use_demo'

export const UNAUTHORIZED_EVENT = 'nassau:unauthorized'
export const NETWORK_ERROR_MESSAGE =
  'Não foi possível conectar ao servidor. Verifique a conexão e tente novamente.'

export class ApiError extends Error {
  constructor(message, status = 0) {
    super(message)
    this.name = 'ApiError'
    this.status = status
  }
}

// Modo de demonstração (contingência): usa os dados locais de demoApi.js.
export function isDemoMode() {
  return import.meta.env.VITE_USE_DEMO === 'true' || localStorage.getItem(DEMO_KEY) === '1'
}

export function setDemoMode(active) {
  // Sessão real e sessão demo não são compatíveis: limpa para entrar de novo.
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
  if (active) localStorage.setItem(DEMO_KEY, '1')
  else localStorage.removeItem(DEMO_KEY)
}

async function demoCall(path, options, token) {
  if (path === '/auth/login') {
    const { email, password } = JSON.parse(options.body)
    const session = demoLogin(email, password)
    if (!session) throw new ApiError('Conta de demonstração não encontrada.', 401)
    return session
  }
  if (path === '/auth/register') {
    throw new ApiError('O cadastro de pacientes não está disponível no modo de demonstração.')
  }
  return demoRequest(path, options, token)
}

async function request(path, options = {}) {
  const token = localStorage.getItem(TOKEN_KEY)

  if (isDemoMode()) return demoCall(path, options, token)

  const headers = { ...(options.headers || {}) }
  if (!(options.body instanceof FormData) && options.body) {
    headers['Content-Type'] = 'application/json'
  }
  if (token) headers.Authorization = `Bearer ${token}`

  let response
  try {
    response = await fetch(`${API_URL}${path}`, { ...options, headers })
  } catch {
    throw new ApiError(NETWORK_ERROR_MESSAGE)
  }

  const contentType = response.headers.get('content-type') || ''
  let data = {}
  if (contentType.includes('application/json')) {
    data = await response.json().catch(() => ({}))
  } else if (response.ok) {
    data = await response.blob()
  }

  // 401 com sessão ativa: token vencido ou inválido. Limpa a sessão e avisa o app.
  if (response.status === 401 && token && path !== '/auth/login') {
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
    window.dispatchEvent(new Event(UNAUTHORIZED_EVENT))
    throw new ApiError('Sua sessão expirou. Entre novamente.', 401)
  }

  // 403: logado, mas sem permissão para esta operação.
  if (response.status === 403) {
    throw new ApiError('Você não tem permissão para realizar esta operação.', 403)
  }

  if (!response.ok) {
    throw new ApiError(data.message || 'Não foi possível concluir a operação.', response.status)
  }

  return data
}

export const api = {
    login: (email, password) =>
        request("/auth/login", {
            method: "POST",
            body: JSON.stringify({ email, password }),
        }),

    registerPatient: (profile) =>
        request("/auth/register", {
            method: "POST",
            body: JSON.stringify(profile),
        }),

    queue: () => request("/queue"),

    emitTicket: (type) =>
        request("/tickets", {
            method: "POST",
            body: JSON.stringify({ type }),
        }),

    next: (counter) =>
        request("/calls/next", {
            method: "POST",
            body: JSON.stringify({ counter }),
        }),

    repeat: (id) => request(`/calls/${id}/repeat`, { method: "POST" }),
    start: (id) => request(`/tickets/${id}/start`, { method: "POST" }),
    finish: (id) => request(`/tickets/${id}/finish`, { method: "POST" }),
    dashboard: (period) =>
        request(`/reports/summary${period ? `?period=${period}` : ""}`),

    clinicReport: (period) =>
        request(`/reports/clinic?period=${period || "day"}`),

    tickets: (q) => request(`/reports/tickets${q ? `?${q}` : ""}`),
    audit: () => request("/reports/audit"),
    users: () => request("/users"),

    createUser: (payload) =>
        request("/users", {
            method: "POST",
            body: JSON.stringify(payload),
        }),

    appointments: () => request("/appointments/mine"),
    appointment: (id) => request(`/appointments/${id}`),

    createAppointment: ({ values, medicalOrder }) => {
        const body = new FormData();

        for (const [key, value] of Object.entries(values)) {
            body.append(
                key,
                Array.isArray(value) ? JSON.stringify(value) : value,
            );
        }

        if (medicalOrder) body.append("medicalOrder", medicalOrder);

        return request("/appointments", {
            method: "POST",
            body,
        });
    },

    notifications: () => request("/patient/notifications"),

    markNotificationRead: (id) =>
        request(`/patient/notifications/${id}/read`, {
            method: "PATCH",
        }),

    downloadDocument: (id) => request(`/appointments/${id}/document`),

    staffDashboard: () => request("/staff/dashboard"),
    staffQueue: () => request("/staff/queue"),
    staffRequests: () => request("/staff/requests"),

    searchPatients: (query) =>
        request(`/staff/search?q=${encodeURIComponent(query)}`),

    callNextPatient: () =>
        request("/staff/queue/call-next", { method: "POST" }),

    approveRequest: (id) =>
        request(`/staff/appointments/${id}/approve`, { method: "POST" }),

    confirmAppointment: (id, desiredDate, desiredTime) =>
        request(`/staff/appointments/${id}/confirm`, {
            method: "POST",
            body: JSON.stringify({ desiredDate, desiredTime }),
        }),

    arrivePatient: (id) =>
        request(`/staff/appointments/${id}/arrive`, { method: "POST" }),

    startConsultation: (id) =>
        request(`/staff/appointments/${id}/start`, { method: "POST" }),

    startCollection: (id) =>
        request(`/staff/appointments/${id}/collection/start`, {
            method: "POST",
        }),

    finishCollection: (id) =>
        request(`/staff/appointments/${id}/collection/finish`, {
            method: "POST",
        }),

    finishConsultation: (id, staffNote) =>
        request(`/staff/appointments/${id}/finish`, {
            method: "POST",
            body: JSON.stringify({ staffNote }),
        }),

    registerExit: (id) =>
        request(`/staff/appointments/${id}/exit`, { method: "POST" }),

    markNoShow: (id) =>
        request(`/staff/appointments/${id}/no-show`, { method: "POST" }),

    cancelAppointment: (id, note) =>
        request(`/staff/appointments/${id}/cancel`, {
            method: "POST",
            body: JSON.stringify({ note }),
        }),

    health: () => request("/health"),
};
