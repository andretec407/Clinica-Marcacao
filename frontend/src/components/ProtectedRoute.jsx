import { Navigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'

const homeByRole = { PACIENTE: '/paciente', ATENDENTE: '/atendimento' }

export function ProtectedRoute({ children, roles }) {
  const { user } = useAuth()

  if (!user) return <Navigate to="/login" replace />

  // Perfil sem acesso: manda para a área do próprio perfil (ou para a Home, se o perfil for desconhecido).
  if (roles && !roles.includes(user.role)) {
    return <Navigate to={homeByRole[user.role] || '/'} replace />
  }

  return children
}
