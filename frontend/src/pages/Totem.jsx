import { useState } from 'react'
import { api } from '../services/api'
import { ErrorAlert } from '../components/ErrorAlert'

const typeLabel = {
  SP: 'Prioritária',
  SE: 'Retirada de Exames',
  SG: 'Geral',
}

export function Totem() {
  const [ticket, setTicket] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [lastType, setLastType] = useState(null)

  async function emit(type) {
    setError('')
    setLastType(type)
    setBusy(true)

    try {
      const data = await api.emitTicket(type)
      setTicket(data.ticket)
    } catch (problem) {
      setError(problem.message)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="container page totem">
      <div className="section-head">
        <div>
          <span className="eyebrow">AUTOATENDIMENTO</span>
          <h1>Retire sua senha</h1>
          <p>Escolha o tipo de atendimento. Não é necessário informar seus dados.</p>
        </div>
      </div>

      {busy && <p className="muted" role="status">Emitindo senha…</p>}
      <ErrorAlert message={error} onRetry={lastType ? () => emit(lastType) : undefined} />

      {ticket ? (
        <div className="ticket">
          <span>Senha emitida</span>
          <strong>{ticket.number}</strong>
          <p>Tipo: {typeLabel[ticket.type] || ticket.type}</p>
          <small>Aguarde o painel. Guarde sua senha.</small>
          <button className="btn ghost" onClick={() => setTicket(null)}>
            Emitir outra
          </button>
        </div>
      ) : (
        <div className="ticket-options">
          <button disabled={busy} onClick={() => emit('SP')}>
            <b>SP</b>
            <span>Senha Prioritária</span>
            <small>Atendimento prioritário</small>
          </button>

          <button disabled={busy} onClick={() => emit('SE')}>
            <b>SE</b>
            <span>Retirada de Exames</span>
            <small>Atendimento operacional especial</small>
          </button>

          <button disabled={busy} onClick={() => emit('SG')}>
            <b>SG</b>
            <span>Senha Geral</span>
            <small>Atendimento geral</small>
          </button>
        </div>
      )}
    </div>
  )
}
