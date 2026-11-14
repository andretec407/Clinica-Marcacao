import { createContext, useContext, useEffect, useMemo, useState } from 'react'
import { api, UNAUTHORIZED_EVENT } from '../services/api'

const AuthContext = createContext(null)

const TOKEN_KEY = 'nassau_token'
const USER_KEY = 'nassau_user'
export const NOTICE_KEY = 'nassau_notice'

// Restaura a sessão após atualizar a página. A senha nunca é guardada.
function readStoredUser() {
  try {
    if (!localStorage.getItem(TOKEN_KEY)) return null
    const raw = localStorage.getItem(USER_KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(readStoredUser)

  function persist(data) {
    localStorage.setItem(TOKEN_KEY, data.token)
    localStorage.setItem(USER_KEY, JSON.stringify(data.user))
    setUser(data.user)
    return data.user
  }

  async function login(email, password) {
    return persist(await api.login(email, password))
  }

  async function registerPatient(profile) {
    return persist(await api.registerPatient(profile))
  }

  function logout() {
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
    setUser(null)
  }

  // Resposta 401 da API: encerra a sessão; ProtectedRoute redireciona para /login.
  useEffect(() => {
    function handleUnauthorized() {
      sessionStorage.setItem(NOTICE_KEY, 'Sua sessão expirou. Entre novamente.')
      setUser(null)
    }
    window.addEventListener(UNAUTHORIZED_EVENT, handleUnauthorized)
    return () => window.removeEventListener(UNAUTHORIZED_EVENT, handleUnauthorized)
  }, [])

  const value = useMemo(
    () => ({ user, login, registerPatient, logout, isAuthenticated: !!user }),
    [user]
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
  return useContext(AuthContext)
}
