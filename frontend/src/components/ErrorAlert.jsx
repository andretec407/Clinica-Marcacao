import { NETWORK_ERROR_MESSAGE, isDemoMode, setDemoMode } from '../services/api'

function enableDemo() {
  setDemoMode(true)
  window.location.assign('/login')
}

// Mensagem de erro com ação de "Tentar novamente" e, se o servidor estiver fora do ar,
// a opção de usar os dados de contingência (modo de demonstração).
export function ErrorAlert({ message, onRetry }) {
  if (!message) return null
  const offline = message === NETWORK_ERROR_MESSAGE && !isDemoMode()

  return (
    <div className="alert error" role="alert">
      <p>{message}</p>
      {(onRetry || offline) && (
        <div className="alert-actions">
          {onRetry && (
            <button type="button" className="btn small" onClick={onRetry}>
              Tentar novamente
            </button>
          )}
          {offline && (
            <button type="button" className="btn ghost small" onClick={enableDemo}>
              Usar dados de demonstração
            </button>
          )}
        </div>
      )}
    </div>
  )
}
