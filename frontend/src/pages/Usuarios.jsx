import { useEffect, useState } from 'react'
import { api } from '../services/api'
import { ErrorAlert } from '../components/ErrorAlert'
import { Loading } from '../components/Loading'

const emptyForm = { name: '', email: '', password: '', role: 'ATENDENTE' }

export function Usuarios() {
  const [users, setUsers] = useState([])
  const [form, setForm] = useState(emptyForm)
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)

  async function load() {
    setLoading(true)
    try {
      const data = await api.users()
      setUsers(data.users || [])
      setError('')
    } catch (problem) {
      setError(problem.message)
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    load()
  }, [])

  async function submit(event) {
    event.preventDefault()
    setMessage('')
    setError('')

    try {
      await api.createUser(form)
      setForm(emptyForm)
      setMessage('Usuário cadastrado.')
      await load()
    } catch (problem) {
      setError(problem.message)
    }
  }

  const change = (field, value) => setForm(previous => ({ ...previous, [field]: value }))

  return (
    <div className="container page">
      <div className="section-head">
        <div>
          <span className="eyebrow">GESTÃO</span>
          <h1>Usuários</h1>
          <p>Cadastro disponível para o perfil atendente.</p>
        </div>
      </div>

      {message && <div className="alert success">{message}</div>}
      <ErrorAlert message={error} onRetry={load} />

      <div className="operator-grid">
        <form className="panel form" onSubmit={submit}>
          <h2>Novo usuário</h2>
          <label>Nome<input value={form.name} onChange={e => change('name', e.target.value)} required /></label>
          <label>E-mail<input type="email" value={form.email} onChange={e => change('email', e.target.value)} required /></label>
          <label>Senha<input type="password" value={form.password} onChange={e => change('password', e.target.value)} required minLength="8" /></label>
          <label>Perfil
            <select value={form.role} onChange={e => change('role', e.target.value)}>
              <option>ATENDENTE</option>
            </select>
          </label>
          <button className="btn primary">Cadastrar</button>
        </form>

        <div className="panel">
          <h2>Usuários cadastrados</h2>
          {loading && <Loading />}
          {!loading && !error && users.length === 0 && <p className="muted">Nenhum usuário cadastrado.</p>}
          {users.length > 0 && (
            <table>
              <thead><tr><th>Nome</th><th>E-mail</th><th>Perfil</th></tr></thead>
              <tbody>
                {users.map(u => <tr key={u.id}><td>{u.name}</td><td>{u.email}</td><td>{u.role}</td></tr>)}
              </tbody>
            </table>
          )}
        </div>
      </div>
    </div>
  )
}
